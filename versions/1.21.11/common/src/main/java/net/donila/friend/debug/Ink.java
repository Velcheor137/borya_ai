package net.donila.friend.debug;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.Marker;
import org.slf4j.event.Level;
import org.slf4j.helpers.LegacyAbstractLogger;
import org.slf4j.helpers.MessageFormatter;

/**
 * Journals and the log go to the disk from a thread of their own. A busy disk answers in seconds, and neither the
 * server tick nor the frame may wait for it.
 */
public final class Ink {
    private static final ExecutorService HAND = Executors.newSingleThreadExecutor(work -> {
        Thread thread = new Thread(work, "Borya journals");
        thread.setDaemon(true);
        return thread;
    });

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            HAND.shutdown();
            try {
                HAND.awaitTermination(3L, TimeUnit.SECONDS);
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
            }
        }, "Borya journals end"));
    }

    private Ink() {
    }

    /** The file is created at once, so a wrong place is known right away. */
    public static BufferedWriter file(Path file) throws IOException {
        return new BufferedWriter(new Later(Files.newBufferedWriter(file, StandardCharsets.UTF_8)));
    }

    public static Logger log(Logger real) {
        return new LaterLog(real);
    }

    private static void later(Runnable work) {
        if (!HAND.isShutdown()) {
            HAND.execute(work);
        }
    }

    /** A failure on the disk is thrown at the next line: the one who writes switches the journal off. */
    static final class Later extends Writer {
        private final Writer out;
        private volatile IOException failure;

        Later(Writer out) {
            this.out = out;
        }

        @Override
        public void write(char[] text, int from, int length) throws IOException {
            String piece = new String(text, from, length);
            this.does(() -> this.out.write(piece));
        }

        @Override
        public void flush() throws IOException {
            this.does(this.out::flush);
        }

        @Override
        public void close() {
            later(() -> {
                try {
                    this.out.close();
                } catch (IOException trouble) {
                    this.failure = trouble;
                }
            });
        }

        private void does(Work work) throws IOException {
            if (this.failure != null) {
                throw new IOException(this.failure);
            }

            later(() -> {
                try {
                    work.run();
                } catch (IOException trouble) {
                    this.failure = trouble;
                }
            });
        }
    }

    private interface Work {
        void run() throws IOException;
    }

    /** The words are put together at once, since Borya moves on; only the writing waits. */
    private static final class LaterLog extends LegacyAbstractLogger {
        private final transient Logger real;

        LaterLog(Logger real) {
            this.real = real;
            this.name = real.getName();
        }

        @Override
        protected String getFullyQualifiedCallerName() {
            return null;
        }

        @Override
        protected void handleNormalizedLoggingCall(Level level, Marker marker, String text, Object[] with, Throwable trouble) {
            String line = MessageFormatter.basicArrayFormat(text, with);
            later(() -> this.real.atLevel(level).setCause(trouble).log(line));
        }

        @Override
        public boolean isTraceEnabled() {
            return this.real.isTraceEnabled();
        }

        @Override
        public boolean isDebugEnabled() {
            return this.real.isDebugEnabled();
        }

        @Override
        public boolean isInfoEnabled() {
            return this.real.isInfoEnabled();
        }

        @Override
        public boolean isWarnEnabled() {
            return this.real.isWarnEnabled();
        }

        @Override
        public boolean isErrorEnabled() {
            return this.real.isErrorEnabled();
        }
    }
}
