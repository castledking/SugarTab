package net.minecraft;

import java.applet.Applet;
import java.applet.AppletContext;
import java.applet.AppletStub;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.net.MalformedURLException;
import java.net.URL;

/**
 * Starts a client before 1.6 as launchers did, because only the applet of the game takes a server to join. Forge looks for
 * this name to put its own applet in place of the first one. Arguments: name, address, port.
 */
public final class Launcher extends Applet implements AppletStub {
    private final String[] values;

    private Launcher(String[] values) {
        this.values = values;
        this.setLayout(new BorderLayout());
        this.setPreferredSize(new Dimension(854, 480));
    }

    public static void main(String[] values) throws ReflectiveOperationException {
        Launcher launcher = new Launcher(values);
        Frame window = new Frame("Minecraft");
        window.setUndecorated(true);
        window.setLayout(new BorderLayout());
        window.add(launcher, BorderLayout.CENTER);
        window.pack();
        window.setVisible(true);
        launcher.replace((Applet) Class.forName("net.minecraft.client.MinecraftApplet").getConstructor().newInstance());
    }

    public void replace(Applet game) {
        game.setStub(this);
        game.setSize(this.getWidth(), this.getHeight());
        this.add(game, BorderLayout.CENTER);
        this.validate();
        game.init();
        game.start();
    }

    @Override
    public String getParameter(String name) {
        switch (name) {
            case "username": return this.values[0];
            case "sessionid": return "0";
            case "stand-alone": return "true";
            case "server": return this.values.length > 1 ? this.values[1] : null;
            case "port": return this.values.length > 2 ? this.values[2] : null;
            default: return null;
        }
    }

    @Override
    public URL getDocumentBase() {
        try {
            return new URL("http://www.minecraft.net/game/");
        } catch (MalformedURLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public URL getCodeBase() {
        return this.getDocumentBase();
    }

    @Override
    public boolean isActive() {
        return true;
    }

    @Override
    public AppletContext getAppletContext() {
        return null;
    }

    @Override
    public void appletResize(int width, int height) {
    }
}
