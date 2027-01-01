package com.github.ibanetchep.artisanguilds.service;

import com.github.ibanetchep.artisanguilds.Fixture;
import net.artisanmc.modules.api.text.TextApi;
import net.artisanmc.modules.api.translation.MessageBundle;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The names of the ranks as players read them. */
class RankNamesTest {

    @ParameterizedTest
    @CsvSource({"en, Member, Founder", "fr, Membre, Fondateur", "de, Mitglied, Gründer"})
    void aNewGuildsRanksAreNamedInTheServersLanguage(String lang, String lowest, String highest) throws Exception {
        List<String> names = DefaultRank.create(messagesIn(lang)).stream().map(r -> plain(r.getName())).toList();

        assertEquals(lowest, names.getFirst());
        assertEquals(highest, names.getLast());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "fr", "es", "pt", "de", "ru", "pl", "zh"})
    void everyLanguageNamesTheDefaultRanks(String lang) throws Exception {
        var section = Objects.requireNonNull(langFile(lang).getConfigurationSection("messages.default_ranks"), lang);
        assertEquals(DefaultRank.values().length, section.getValues(false).values().stream().distinct().count(), lang);
    }

    @Test
    void aServerWhoseLangFileLacksTheNamesGetsEnglishOnes() {
        MessageBundle bundle = mock(MessageBundle.class);
        when(bundle.getDefaultLang()).thenReturn("fr");
        var messages = new GuildMessages(bundle, TextApi.NOOP, new Fixture.FakePlatform());

        assertEquals("Member", plain(DefaultRank.create(messages).getFirst().getName()));
    }

    @Test
    void aRanksColourStopsWhereItsNameEnds() {
        String closed = GuildMessages.closedTags("<color:#2980b9>Moderator");

        assertEquals("Moderator", plain(closed));
        assertTrue(closed.endsWith(">") && closed.contains("</"), closed);
    }

    @Test
    void membersReadTheNewRankInColourWhenSomeoneIsPromoted() throws Exception {
        Fixture f = new Fixture();
        f.bundle.texts.put(Msg.PROMOTE_SUCCESS.key(), "promoted to %rank%!");
        var owner = f.player("Steve");
        var member = f.player("Alex");
        f.guilds.createGuild(owner, "Smiths");
        f.guilds.invite(owner, member.getUniqueId(), "Alex");
        f.guilds.joinGuild(member, f.registry.byName("Smiths"));
        f.registry.byName("Smiths").getRanks().get(1).setName("<red>Officer");

        f.guilds.promote(owner, member.getUniqueId());

        assertEquals("promoted to <red>Officer</red>!", f.bundle.keysSentTo(member).getLast());
    }

    private static GuildMessages messagesIn(String lang) throws Exception {
        YamlConfiguration file = langFile(lang);
        MessageBundle bundle = mock(MessageBundle.class);
        when(bundle.getDefaultLang()).thenReturn(lang);
        for (String key : file.getKeys(true)) if (file.isString(key)) when(bundle.find(lang, key)).thenReturn(file.getString(key));
        return new GuildMessages(bundle, TextApi.NOOP, new Fixture.FakePlatform());
    }

    private static YamlConfiguration langFile(String lang) throws Exception {
        try (var in = RankNamesTest.class.getResourceAsStream("/lang/" + lang + ".yml")) {
            return YamlConfiguration.loadConfiguration(new InputStreamReader(Objects.requireNonNull(in, lang), StandardCharsets.UTF_8));
        }
    }

    private static String plain(String miniMessage) {
        return MiniMessage.miniMessage().stripTags(miniMessage);
    }
}
