package codes.castled.sugartab.neoforge;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Only has the mixins for the running version of the game. */
public final class MixinPlugin implements IMixinConfigPlugin {
    /** The build puts the names here, as each version may have others. */
    private List<String> mixins;

    @Override
    public void onLoad(String mixinPackage) {
        String file = "/" + mixinPackage.replace('.', '/') + "/" + Versions.folder() + ".txt";
        try (java.io.InputStream in = MixinPlugin.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IllegalStateException("SugarTab has nothing for this version of Minecraft, " + Versions.folder());
            }
            this.mixins = List.of(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim().split("\n"));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Override
    public List<String> getMixins() {
        return this.mixins;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        return true;
    }

    @Override
    public void acceptTargets(Set<String> mine, Set<String> others) {
    }

    @Override
    public void preApply(String target, ClassNode type, String mixin, IMixinInfo info) {
    }

    @Override
    public void postApply(String target, ClassNode type, String mixin, IMixinInfo info) {
    }
}
