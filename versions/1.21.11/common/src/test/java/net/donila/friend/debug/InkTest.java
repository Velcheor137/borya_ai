package net.donila.friend.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;
import org.slf4j.Marker;
import org.slf4j.event.Level;
import org.slf4j.helpers.LegacyAbstractLogger;

class InkTest {
    /** A disk that answers only when it is let go. */
    private static final class SlowDisk extends Writer {
        final CountDownLatch free = new CountDownLatch(1);
        final CountDownLatch closed = new CountDownLatch(1);
        final StringBuffer got = new StringBuffer();

        @Override
        public void write(char[] text, int from, int length) throws IOException {
            try {
                this.free.await();
            } catch (InterruptedException stopped) {
                throw new IOException(stopped);
            }
            this.got.append(text, from, length);
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
            this.closed.countDown();
        }
    }

    @Test
    void theGameDoesNotWaitForSlowDisk() throws Exception {
        SlowDisk disk = new SlowDisk();
        BufferedWriter journal = new BufferedWriter(new Ink.Later(disk));
        StringBuilder all = new StringBuilder();
        try {
            assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
                for (int i = 0; i < 2000; i++) {
                    journal.write("line " + i + "\n");
                    journal.flush();
                    all.append("line ").append(i).append('\n');
                }
                journal.close();
            });
            assertEquals("", disk.got.toString(), "the disk still thinks");
        } finally {
            disk.free.countDown();
        }

        assertTrue(disk.closed.await(5L, TimeUnit.SECONDS));
        assertEquals(all.toString(), disk.got.toString(), "every line, in order");
    }

    @Test
    void aBrokenDiskIsHeardAtOneOfTheNextLines() throws Exception {
        CountDownLatch tried = new CountDownLatch(1);
        Writer journal = new Ink.Later(new Writer() {
            @Override
            public void write(char[] text, int from, int length) throws IOException {
                tried.countDown();
                throw new IOException("no space");
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        journal.write("first");
        assertTrue(tried.await(5L, TimeUnit.SECONDS));
        assertThrows(IOException.class, () -> {
            for (int i = 0; i < 500; i++) {
                journal.write("next");
                Thread.sleep(10L);
            }
        });
    }

    @Test
    void theFileHoldsWhatWasWritten(@TempDir Path folder) throws Exception {
        Path path = folder.resolve("журнал.txt");
        try (BufferedWriter journal = Ink.file(path)) {
            journal.write("Боря идёт\n");
        }
        for (int i = 0; i < 500 && Files.size(path) == 0L; i++) {
            Thread.sleep(10L);
        }
        assertEquals("Боря идёт\n", Files.readString(path));
        assertThrows(IOException.class, () -> Ink.file(folder.resolve("нет").resolve("журнал.txt")));
    }

    @Test
    void theLogKeepsTheWordsOfThatMoment() throws Exception {
        List<String> got = new CopyOnWriteArrayList<>();
        CountDownLatch free = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);
        Logger log = Ink.log(new LegacyAbstractLogger() {
            @Override
            protected String getFullyQualifiedCallerName() {
                return null;
            }

            @Override
            protected void handleNormalizedLoggingCall(Level level, Marker marker, String text, Object[] with, Throwable trouble) {
                try {
                    free.await();
                } catch (InterruptedException stopped) {
                    Thread.currentThread().interrupt();
                }
                got.add(level + " " + text + (trouble == null ? "" : " " + trouble.getMessage()));
                done.countDown();
            }

            @Override
            public boolean isTraceEnabled() {
                return false;
            }

            @Override
            public boolean isDebugEnabled() {
                return false;
            }

            @Override
            public boolean isInfoEnabled() {
                return true;
            }

            @Override
            public boolean isWarnEnabled() {
                return true;
            }

            @Override
            public boolean isErrorEnabled() {
                return true;
            }
        });
        StringBuilder place = new StringBuilder("1 2 3");
        log.info("stands at {}, says {}", place, "{}");
        log.debug("nobody asked");
        log.warn("trouble {}", 7, new IOException("disk"));
        place.setLength(0);
        free.countDown();
        assertTrue(done.await(5L, TimeUnit.SECONDS));
        assertEquals(List.of("INFO stands at 1 2 3, says {}", "WARN trouble 7 disk"), got);
    }
}
