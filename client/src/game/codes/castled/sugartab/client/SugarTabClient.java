package codes.castled.sugartab.client;

import codes.castled.sugartab.Config;
import codes.castled.sugartab.Game;
import codes.castled.sugartab.SugarTab;
import codes.castled.sugartab.protocol.Protocol;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.util.ReferenceCountUtil;
import java.util.Collection;
import java.util.Collections;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.game.ChatScreen;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.CustomPayloadS2CPacket;
import net.minecraft.text.LiteralText;

/** Connects the shared part with the game. The entry points of the loaders call {@link #tick} and {@link #replace}. */
public class SugarTabClient implements Game {
    private static final String HANDLER = "sugartab";
    private static SugarTabClient instance;

    private final Minecraft minecraft;
    private final SugarTab mod;
    private volatile ClientPlayNetworkHandler server;
    private Object world;

    protected SugarTabClient(Minecraft minecraft, String loader) {
        this.minecraft = minecraft;
        this.mod = new SugarTab(Config.load(this.minecraft.gameDir.toPath().resolve("config").resolve("sugartab.properties")), this, MinecraftVersion.GAME + " " + loader);
        instance = this;
    }

    /** Once per tick on the main thread, also in menus. */
    public static void tick(Minecraft minecraft, String loader) {
        if (instance == null) {
            new SugarTabClient(minecraft, loader);
        }
        instance.tick();
    }

    static SugarTab mod() {
        return instance.mod;
    }

    static long now() {
        return System.nanoTime() / 1_000_000;
    }

    /** The normal chat becomes the one with completion. Chats of other mods stay what they are. */
    public static Screen replace(Screen screen) {
        return instance != null && screen != null && screen.getClass() == ChatScreen.class ? new CompletingChatScreen(((ChatScreen) screen).initialChatText) : screen;
    }

    private void tick() {
        ClientPlayNetworkHandler server = this.minecraft.getNetworkHandler();
        if (this.minecraft.world == null || server == null) {
            if (this.server != null) {
                this.mod.left();
            }
            this.server = null;
            this.world = null;
        } else if (server != this.server || this.minecraft.world != this.world) {
            if (server != this.server && this.server != null) {
                this.mod.left();
            }
            this.server = server;
            this.world = this.minecraft.world;
            this.listen(server.connection.channel);
            this.mod.joined();
        }
        this.mod.tick(now());
    }

    /** Takes the messages for this mod out before the game or another mod wonders about them. */
    private void listen(Channel channel) {
        if (channel.pipeline().get(HANDLER) != null || channel.pipeline().get("packet_handler") == null) {
            return;
        }
        final SugarTab mod = this.mod;
        channel.pipeline().addBefore("packet_handler", HANDLER, new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext context, Object packet) throws Exception {
                if (packet instanceof CustomPayloadS2CPacket && Protocol.CHANNEL.equals(((CustomPayloadS2CPacket) packet).getChannel())) {
                    ClientPlayNetworkHandler active = SugarTabClient.this.server;
                    CustomPayloadS2CPacket payload = (CustomPayloadS2CPacket) packet;
                    // 1.7 stores byte arrays. Later clients hand us a reference-counted buffer.
                    Object data = payload.getData();
                    try {
                        if (active != null && active.connection.channel == channel && data != null
                                && (data instanceof byte[] ? ((byte[]) data).length : ((ByteBuf) data).readableBytes()) <= 30_000) {
                            mod.received(Version.bytes(payload));
                        }
                    } finally {
                        ReferenceCountUtil.release(data);
                    }
                } else {
                    super.channelRead(context, packet);
                }
            }
        });
    }

    @Override
    public Collection<String> players() {
        return this.minecraft.getNetworkHandler() == null ? Collections.<String>emptyList() : Version.players(this.minecraft.getNetworkHandler());
    }

    @Override
    public Collection<String> clientCommands() {
        return Collections.emptyList();
    }

    @Override
    public boolean canAskNatively() {
        return true;
    }

    @Override
    public boolean askNatively(String text) {
        if (this.minecraft.getNetworkHandler() == null) {
            return false;
        }
        this.minecraft.getNetworkHandler().sendPacket(Version.request(this.minecraft, text));
        return true;
    }

    @Override
    public boolean send(byte[] message) {
        if (this.minecraft.getNetworkHandler() == null) {
            return false;
        }
        this.minecraft.getNetworkHandler().sendPacket(Version.payload(Protocol.CHANNEL, message));
        return true;
    }

    @Override
    public void openSettings() {
        this.minecraft.openScreen(new SettingsScreen(null));
    }

    @Override
    public void print(String line) {
        this.minecraft.gui.getChat().addMessage(new LiteralText(line));
    }
}
