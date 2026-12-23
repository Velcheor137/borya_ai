package net.donila.friend.chat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.donila.friend.settings.AiSettings;

/** The «check» button: is there a connection, is the key accepted, do functions and pictures work. */
public final class ChatCheck {
    private ChatCheck() {
    }

    /** {@code show} gets a translation key and may be called from another thread. */
    public static void run(Consumer<String> show) {
        ChatApi.Access access = AiSettings.access();
        if (access.key() != null && access.key().trim().chars().anyMatch(c -> c <= ' ' || c > '~')) {
            show.accept("mcfriend.chat.check.sign");
            return;
        }
        boolean eyes = AiSettings.eyes();
        List<ChatApi.Message> order = List.of(new ChatApi.Message("user", "Игрок просит: «Пойдём со мной». Вызови функцию " + ChatApi.FUNCTION + "."));
        ChatApi.ask(access, order, Deed.schema(false)).handle((reply, error) -> {
            if (error == null) {
                return reply.call() != null ? CompletableFuture.completedFuture(true) : CompletableFuture.completedFuture(false);
            }
            if (trouble(error) != Reply.Trouble.SETTINGS) {
                throw new CompletionException(cause(error));
            }
            return ChatApi.ask(access, List.of(new ChatApi.Message("user", "Привет!")), null).thenApply(words -> false);
        }).thenCompose(works -> works).thenCompose(functions -> {
            if (!functions || !eyes) {
                return CompletableFuture.completedFuture(new boolean[]{functions, false});
            }
            return ChatApi.ask(access, List.of(new ChatApi.Message("user", "Какого цвета картинка? Ответь одним словом.", sample())), null).handle((reply, error) -> {
                if (error != null && trouble(error) != Reply.Trouble.SETTINGS) {
                    throw new CompletionException(cause(error));
                }
                return new boolean[]{true, error == null};
            });
        }).whenComplete((can, error) -> {
            if (error != null) {
                show.accept("mcfriend.chat.check." + trouble(error).name().toLowerCase(java.util.Locale.ROOT));
                return;
            }
            AiSettings.checked(can[0], can[1] || !eyes);
            show.accept(!can[0] ? "mcfriend.chat.check.words" : !eyes ? "mcfriend.chat.check.ok" : can[1] ? "mcfriend.chat.check.eyes" : "mcfriend.chat.check.blind");
        });
    }

    private static Throwable cause(Throwable error) {
        return error instanceof CompletionException && error.getCause() != null ? cause(error.getCause()) : error;
    }

    private static Reply.Trouble trouble(Throwable error) {
        return cause(error) instanceof Reply.Failed failed ? failed.trouble : Reply.Trouble.NETWORK;
    }

    private static byte[] sample() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 64, 64);
        g.dispose();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
