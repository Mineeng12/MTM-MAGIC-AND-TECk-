package com.magictech.book;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The words in the Starter Book. Plain text and no Minecraft classes, so the server can check it with /mtm book check.
 * Keep the wording true to the build: when a feature changes, change its line here too.
 */
public final class StarterBookContent {
    private StarterBookContent() {}

    /** The contents page has room for this many sections. */
    public static final int MAX_SECTIONS = 10;

    public record Section(String title, List<String> paragraphs) {}

    public static final String COVER_TITLE = "Magic and Technology";
    public static final String COVER_TEXT =
            "Starter Book. Given once, the first time you join a world. Right-click it any time to read it again.";

    public static final List<Section> SECTIONS = List.of(
            new Section("What this is", List.of(
                    "Magic and Technology is a trailer build: a small slice of a bigger mod, made so it can be filmed and tested. It is not the full mod.",
                    "The technology is invented to look good on camera. Its numbers, recipes and looks are placeholders.")),

            new Section("Getting started", List.of(
                    "Turn cheats on in a Creative world. Open the Magic & Technology tab in the creative inventory, or type /mtm kit to get almost everything at once.",
                    "Build diagrams on flat ground. Press F5 to see the rank auras from behind.")),

            new Section("Ranks and auras", List.of(
                    "Every player and every monster has a rank, shown as a coloured particle aura. The ladder is Iron (grey), Bronze (bronze-brown), Silver (white), Gold (gold), Diamond (cyan) and Transcendent (rainbow).",
                    "Raising a player's rank plays a breakthrough: a title, rings of colour and lightning. Monsters get a rank from their species. A monster far above its normal rank is drawn bigger.")),

            new Section("Essences", List.of(
                    "There are 31 essences, such as Time, Space and Fire. Each one is its own item.",
                    "Right-click an essence item to absorb it. Right-click an Essence Orb to absorb a random essence from the area around you. You can absorb at most 4 different essences, and carry at most 4 at once.",
                    "Special essences also call down a lightning strike.")),

            new Section("The Rune Book", List.of(
                    "The Rune Book holds up to five diagram scrolls. To file a scroll, hold it in your other hand and right-click the book. To take the selected scroll out, right-click the book in the air with an empty other hand.",
                    "Sneak and right-click the book to select the next scroll. Right-click the ground to project the selected scroll: its temple of rune spots appears as a hologram.")),

            new Section("Placing runes", List.of(
                    "Each scroll is a temple of rune spots. For 6 seconds the runes show in their colours on their spots, then they vanish. Place them from memory.",
                    "Hold a rune in your other hand and right-click a rune spot with the Sand Bag to place it. A cyan sparkle means it is on the right spot; a red puff means it is not. Right-click a placed spot with an empty other hand to take the rune off. Sneak and right-click the Sand Bag to see your score.",
                    "Place a Mana Accumulator on each magenta spot. It collects mana slowly. You need 80% or more to recognise the drawing. Right-click an accumulator to read its mana. A recognised drawing makes its runes glow and a shockwave roll out.")),

            new Section("The five diagrams", List.of(
                    "Trap Diagram (3x3): an explosion rune and an invisibility rune. Once the accumulator is placed it hides. Anyone except the player who placed it sets it off by walking across. A zombie works well for this.",
                    "Launch Circle (3x3) and Healing Ring (7x7): their effects are placeholders in this build.",
                    "Disguise Circle (7x7): a light rune and a mind rune. Stand in the circle and throw a gold ingot in. Monsters that are not above the rank it shows lose interest in you.",
                    "Anomaly Circle (10x10): throw rotten flesh, a bone, gunpowder, a spider eye, an ender pearl or a blaze rod in. After a 5 second countdown with lightning, a Diamond-rank monster tears through.")),

            new Section("Tech and power", List.of(
                    "Ten machines are in the build. Three make power: the Combustion Dynamo (burns fuel), the Solar Array (needs daylight and an open sky) and the Essence Reactor (burns essences). The Energy Cube stores power. The rest use it: the Macerator, Electric Smelter, Compressor, Alloy Smelter, Mixer and Incinerator.",
                    "Wires carry power: Copper 32 E per tick, Steel 128 E per tick and Bronze 512 E per tick. A network runs only as fast as its slowest wire. A machine with too little power stalls until more arrives.",
                    "Right-click a machine to open its screen. The energy bar fills as power arrives, and the status line says what it is doing. JEI, if it is installed, shows every machine recipe.")),

            new Section("Commands", List.of(
                    "/mtm kit gives you the trailer kit. /mtm status shows your rank, disguise, essences and the world settings.",
                    "/mtm spawn <rank> <entity> [count] spawns ranked monsters in front of you. /mtm essence spawn [count] [radius] drops essence items around you.",
                    "/mtm diagram draw <name> draws a diagram where you look, so you can watch it. /mtm runes give <rune> gives rune items. /mtm runes check runs the rune self-checks.",
                    "/mtm book give <players> gives this book again. /mtm book reset <players> lets them get it on their next join. Type /mtm and press Tab for suggestions.")),

            new Section("Good to know", List.of(
                    "Drawings are not saved. A server restart clears them, and a drawing you walk more than 64 blocks away from is dropped.",
                    "Before filming, /time set midnight stops zombies burning in daylight, and /gamerule doMobSpawning false stops extra monsters spawning.",
                    "A tech machine does nothing until it has power and an item in its input slot. Open it and read the status line."))
    );

    /** Plain-text checks of the content. Each line starts with PASS or FAIL. */
    public static List<String> check() {
        List<String> out = new ArrayList<>();
        boolean allHaveText = true;
        boolean noLongParagraph = true;
        boolean uniqueTitles = true;
        Set<String> titles = new HashSet<>();
        for (Section s : SECTIONS) {
            if (s.title().isBlank() || s.paragraphs().isEmpty()) allHaveText = false;
            if (!titles.add(s.title())) uniqueTitles = false;
            for (String p : s.paragraphs()) {
                if (p.isBlank()) allHaveText = false;
                if (p.length() > 400) noLongParagraph = false;
            }
        }
        verdict(out, !SECTIONS.isEmpty() && SECTIONS.size() <= MAX_SECTIONS,
                "contents: " + SECTIONS.size() + " sections (1 to " + MAX_SECTIONS + " fit on the contents page)");
        verdict(out, allHaveText, "every section has a title and text");
        verdict(out, uniqueTitles, "section titles are unique");
        verdict(out, noLongParagraph, "no paragraph is over 400 characters");
        verdict(out, !COVER_TITLE.isBlank() && !COVER_TEXT.isBlank(), "the cover has a title and text");
        return out;
    }

    private static void verdict(List<String> out, boolean ok, String text) {
        out.add((ok ? "PASS " : "FAIL ") + text);
    }
}
