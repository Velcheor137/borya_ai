package net.donila.friend.voice;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import net.donila.friend.McFriend;
import net.donila.friend.platform.Platform;

/** The files of one model. They are fetched once, and every one is checked. */
public final class ModelFiles {
    public enum State { NONE, FETCHES, READY, FAILED }

    private final String name;
    private final String from;
    /** With the SHA-256 of every file. */
    private final Map<String, String> files;
    private final long size;
    private volatile State state = State.NONE;
    private volatile int percent;

    ModelFiles(String name, String from, Map<String, String> files, long size) {
        this.name = name;
        this.from = from;
        this.files = files;
        this.size = size;
    }

    State state() {
        return this.state;
    }

    int percent() {
        return this.percent;
    }

    void failed() {
        this.state = State.FAILED;
    }

    /** Fetches them unless they are here already. After a failure it tries again only when the voice is turned on anew. */
    synchronized void want() {
        if (this.state != State.NONE) {
            return;
        }
        if (this.complete(this.folder())) {
            this.state = State.READY;
            return;
        }
        this.state = State.FETCHES;
        this.percent = 0;
        Thread thread = new Thread(() -> {
            try {
                this.fetch(this.folder());
                this.state = State.READY;
                McFriend.LOGGER.info("Голос: скачано {}", this.name);
            } catch (IOException | RuntimeException e) {
                this.state = State.FAILED;
                McFriend.LOGGER.warn("Голос: не скачалось {}", this.name, e);
            } catch (InterruptedException e) {
                this.state = State.FAILED;
                Thread.currentThread().interrupt();
            }
        }, "Borya voice download");
        thread.setDaemon(true);
        thread.start();
    }

    synchronized void again() {
        if (this.state == State.FAILED) {
            this.state = State.NONE;
        }
    }

    private Path folder() {
        return Platform.get().configDir().resolve("mcfriend").resolve("voice").resolve(this.name);
    }

    boolean complete(Path folder) {
        return this.files.keySet().stream().allMatch(file -> Files.isRegularFile(folder.resolve(file)));
    }

    private void fetch(Path folder) throws IOException, InterruptedException {
        Files.createDirectories(folder);
        try (HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build()) {
            long had = 0L;
            for (Map.Entry<String, String> file : this.files.entrySet()) {
                Path to = folder.resolve(file.getKey());
                if (!Files.isRegularFile(to)) {
                    HttpResponse<InputStream> answer = client.send(HttpRequest.newBuilder(URI.create(this.from + file.getKey())).build(), HttpResponse.BodyHandlers.ofInputStream());
                    try (InputStream in = answer.body()) {
                        if (answer.statusCode() != 200) {
                            throw new IOException("ответ " + answer.statusCode());
                        }
                        this.save(in, to, file.getValue(), had);
                    }
                }
                had += Files.size(to);
            }
        }
    }

    /** The file gets its name only when it is whole. */
    void save(InputStream in, Path to, String sha256, long had) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        Path part = to.resolveSibling(to.getFileName() + ".part");
        try {
            try (DigestInputStream checked = new DigestInputStream(in, digest); OutputStream out = Files.newOutputStream(part)) {
                byte[] piece = new byte[1 << 16];
                long got = had;
                for (int n = checked.read(piece); n >= 0; n = checked.read(piece)) {
                    out.write(piece, 0, n);
                    got += n;
                    this.percent = (int)Math.min(99L, got * 100L / this.size);
                }
            }
            if (!HexFormat.of().formatHex(digest.digest()).equals(sha256)) {
                throw new IOException("файл повреждён, не сошлась контрольная сумма: " + to.getFileName());
            }
            Files.move(part, to, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(part);
        }
    }

    /** The engine may not open a path with Russian letters on Windows, and the folder of the game is often the current one. */
    String plain() {
        Path full = this.folder().toAbsolutePath().normalize();
        Path here = Path.of("").toAbsolutePath();
        boolean ascii = StandardCharsets.US_ASCII.newEncoder().canEncode(full.toString());
        return (!ascii && full.startsWith(here) ? here.relativize(full) : full).toString();
    }
}
