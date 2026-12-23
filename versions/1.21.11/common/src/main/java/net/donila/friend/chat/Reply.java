package net.donila.friend.chat;

/** What the model answered: words, at most one deed, and the price of the request. */
public record Reply(String text, Call call, int promptTokens, int cachedTokens, int answerTokens) {

    /** Arguments of the only function the model may call. Absent values are empty or zero. */
    public record Call(String action, int number, String choice, String text, String place, String then) {
        public Call(String action, int number, String choice, String text, String place) {
            this(action, number, choice, text, place, "");
        }
    }

    public enum Trouble {
        KEY("ключ не принят, проверь его в настройках мода"),
        MONEY("на счёте провайдера кончились деньги"),
        BUSY("провайдер просит подождать, попробуй чуть позже"),
        SETTINGS("провайдер не понял запрос, проверь модель и адрес в настройках мода"),
        TIMEOUT("модель не ответила вовремя"),
        NETWORK("нет связи с моделью"),
        BROKEN("модель ответила неразборчиво");

        public final String word;

        Trouble(String word) {
            this.word = word;
        }
    }

    /** The request failed. The message never carries the answer body or the key. */
    public static final class Failed extends RuntimeException {
        public final Trouble trouble;

        public Failed(Trouble trouble, String detail) {
            super(trouble + (detail.isEmpty() ? "" : ": " + detail));
            this.trouble = trouble;
        }
    }
}
