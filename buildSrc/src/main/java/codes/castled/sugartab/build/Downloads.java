package codes.castled.sugartab.build;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Gets files once, and only ever the same ones: gradle/downloads.txt has the hash of everything that a build needs. With
 * -Psugartab.lock=true, files that are not in there yet are added to it.
 */
final class Downloads {
    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build();
    private static final Object WRITING = new Object();

    private final Path cache, lock;
    private final boolean add;

    Downloads(Path cache, Path lock, boolean add) {
        this.cache = cache;
        this.lock = lock;
        this.add = add;
    }

    Path get(String url) throws IOException {
        String expected = this.locked().get(url);
        if (expected == null && !this.add) {
            throw new IOException(url + " is not in " + this.lock.getFileName() + ". Build with -Psugartab.lock=true to add it");
        }
        Path file = this.cache.resolve(url.substring(url.indexOf("//") + 2).replace(':', '_').replace('?', '_'));
        if (!Files.exists(file) || expected != null && !hash(file).equals(expected)) {
            Files.createDirectories(file.getParent());
            Path part = Files.createTempFile(file.getParent(), "part", null);
            try {
                HttpResponse<Path> response = HTTP.send(HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "generic-client").timeout(Duration.ofMinutes(3)).build(), HttpResponse.BodyHandlers.ofFile(part));
                if (response.statusCode() != 200) {
                    throw new IOException(url + " answered " + response.statusCode());
                }
                Files.move(part, file, StandardCopyOption.ATOMIC_MOVE); // another task may read it at the same time
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException(e);
            } finally {
                Files.deleteIfExists(part);
            }
        }
        String actual = hash(file);
        if (expected == null) {
            synchronized (WRITING) {
                Map<String, String> all = this.locked();
                all.put(url, actual);
                Files.write(this.lock, all.entrySet().stream().map(entry -> entry.getValue() + " " + entry.getKey()).toList());
            }
        } else if (!actual.equals(expected)) {
            throw new IOException(url + " is not the file that it was: " + actual);
        }
        return file;
    }

    private Map<String, String> locked() throws IOException {
        Map<String, String> locked = new TreeMap<>();
        if (Files.exists(this.lock)) {
            synchronized (WRITING) {
                for (String line : Files.readAllLines(this.lock)) {
                    locked.put(line.substring(65), line.substring(0, 64));
                }
            }
        }
        return locked;
    }

    private static String hash(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[65536];
            for (int read; (read = in.read(buffer)) > 0; ) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
