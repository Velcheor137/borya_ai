package net.donila.friend.talk;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import java.util.Map.Entry;

public final class Met {
    private final Map<Identifier, Integer> howMany = new LinkedHashMap<>();
    private final Set<String> saidTimeN = new HashSet<>();
    private final Map<Identifier, Set<String>> deck = new LinkedHashMap<>();
    private final Map<Identifier, String> pastTense = new LinkedHashMap<>();
    private boolean silent;

    public Set<String> deck(Identifier kind) {
        return this.deck.computeIfAbsent(kind, any -> new HashSet<>());
    }

    public String pastTense(Identifier kind) {
        return this.pastTense.get(kind);
    }

    public void silent(boolean yes) {
        this.silent = yes;
    }

    public void pastTense(Identifier kind, String text) {
        if (!this.silent) {
            this.pastTense.put(kind, text);
        }
    }

    public int met2(Identifier kind) {
        return this.howMany.getOrDefault(kind, 0);
    }

    public void met(Identifier kind) {
        if (!this.silent) {
            this.howMany.merge(kind, 1, Integer::sum);
        }
    }

    public boolean willSayTimeN2(Identifier kind, String text) {
        return this.saidTimeN.contains(key(kind, text));
    }

    public void willSayTimeN(Identifier kind, String text) {
        if (!this.silent) {
            this.saidTimeN.add(key(kind, text));
        }
    }

    public void forgets(Identifier kind) {
        this.howMany.remove(kind);
        this.saidTimeN.removeIf(toward -> toward.startsWith(kind + "|"));
        this.deck.remove(kind);
        this.pastTense.remove(kind);
    }

    public Map<Identifier, Integer> snapshot() {
        return new LinkedHashMap<>(this.howMany);
    }

    private static String key(Identifier kind, String text) {
        return kind + "|" + text;
    }

    public void save(CompoundTag tag) {
        CompoundTag MET = new CompoundTag();

        for (Entry<Identifier, Integer> one : this.howMany.entrySet()) {
            MET.putInt(one.getKey().toString(), one.getValue());
        }

        ListTag timeN = new ListTag();

        for (String toward : this.saidTimeN) {
            timeN.add(StringTag.valueOf(toward));
        }

        CompoundTag decks = new CompoundTag();

        for (Entry<Identifier, Set<String>> one : this.deck.entrySet()) {
            ListTag said = new ListTag();

            for (String text : one.getValue()) {
                said.add(StringTag.valueOf(text));
            }

            decks.put(one.getKey().toString(), said);
        }

        CompoundTag last = new CompoundTag();

        for (Entry<Identifier, String> one : this.pastTense.entrySet()) {
            last.putString(one.getKey().toString(), one.getValue());
        }

        CompoundTag all = new CompoundTag();
        all.put("сколько", MET);
        all.put("один раз", timeN);
        all.put("колода", decks);
        all.put("прошлая", last);
        tag.put("Встречи", all);
    }

    public void load(CompoundTag tag) {
        this.howMany.clear();
        this.saidTimeN.clear();
        this.deck.clear();
        this.pastTense.clear();
        if (tag.contains("Встречи")) {
            CompoundTag all = tag.getCompoundOrEmpty("Встречи");
            CompoundTag MET = all.getCompoundOrEmpty("сколько");

            for (String kind : MET.keySet()) {
                Identifier who2 = Identifier.tryParse(kind);
                if (who2 != null) {
                    this.howMany.put(who2, MET.getIntOr(kind, 0));
                }
            }

            ListTag timeN = all.getListOrEmpty("один раз");

            for (int i = 0; i < timeN.size(); i++) {
                this.saidTimeN.add(timeN.getStringOr(i, ""));
            }

            CompoundTag decks = all.getCompoundOrEmpty("колода");

            for (String kind : decks.keySet()) {
                Identifier who2 = Identifier.tryParse(kind);
                if (who2 != null) {
                    ListTag said = decks.getListOrEmpty(kind);

                    for (int i = 0; i < said.size(); i++) {
                        this.deck(who2).add(said.getStringOr(i, ""));
                    }
                }
            }

            CompoundTag last = all.getCompoundOrEmpty("прошлая");

            for (String kind : last.keySet()) {
                Identifier who2 = Identifier.tryParse(kind);
                if (who2 != null) {
                    this.pastTense.put(who2, last.getStringOr(kind, ""));
                }
            }
        }
    }
}
