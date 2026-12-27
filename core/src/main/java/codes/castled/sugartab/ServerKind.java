package codes.castled.sugartab;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What a server can do, when a modern game joins it through a mod that translates between versions. */
public enum ServerKind {
    /** It sends its commands to every game, which needs no help with them. */
    MODERN,
    /** 1.3.1 to 1.12.2. It answers to Tab, and says nothing before. */
    ANSWERS_TAB,
    /** Before 1.3. It can't answer to Tab either. */
    SILENT;

    private static final Pattern RELEASE = Pattern.compile("1\\.(\\d+)(\\D.*)?"), BEFORE = Pattern.compile("[abc]\\d.*");

    /** @param version as ViaVersion and ViaLegacy call it, like 1.8.x, 1.2.4-1.2.5 or b1.7-b1.7.3. Null when nothing translates */
    public static ServerKind of(String version) {
        if (version == null) {
            return MODERN;
        }
        if (BEFORE.matcher(version).matches()) {
            return SILENT;
        }
        Matcher release = RELEASE.matcher(version);
        if (!release.matches() || release.group(1).length() > 2 || Integer.parseInt(release.group(1)) > 12) {
            return MODERN;
        }
        return Integer.parseInt(release.group(1)) > 2 ? ANSWERS_TAB : SILENT;
    }
}
