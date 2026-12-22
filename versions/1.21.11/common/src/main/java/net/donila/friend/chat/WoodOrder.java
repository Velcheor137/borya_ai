package net.donila.friend.chat;

/** What Borya answers to «наруби N брёвен»: the model hears the number, this decides whether he can keep to it. */
public final class WoodOrder {
    static final int EXACT_TIER = 4;
    static final int MOST = 64;
    static final int MOST_NETHERITE = 128;

    private WoodOrder() {
    }

    /**
     * @param skill the best axe tier Borya has learned to use
     * @param axe the best axe tier he has at hand
     * @return his objection, or an empty string when he can chop exactly this many
     */
    public static String objection(int skill, int axe, int logs) {
        if (skill < EXACT_TIER) {
            return "Я пока не умею рубить точно по счёту. Нарубить сколько смогу?";
        }
        if (axe < EXACT_TIER) {
            return "Мне для такого заказа нужен алмазный топор или лучше. Дашь?";
        }
        int most = axe > EXACT_TIER ? MOST_NETHERITE : MOST;
        if (logs > most) {
            return "Столько за раз не осилю. Нарубить " + most + "?";
        }
        return "";
    }
}
