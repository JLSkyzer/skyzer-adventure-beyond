package fr.eriniumgroup.skyzer.warehouse.traffic;

import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Des robots pressés sur des plans difficiles : jamais deux dans une case, jamais un seul oublié. */
class TrafficTest {

    private static final int STEP = 7, WORK = 20, FROZEN = 6000;

    /** {@code #} rail, {@code v} et {@code ^} Garage dont la porte est dessous ou dessus. */
    private static final Map<String, String[]> MAPS = Map.of(
            "ligne", new String[] {"vv        ", "##########"},
            "garages au bout", new String[] {"         v", "##########", "^         "},
            "garages au milieu", new String[] {"   vv v   ", "##########", "   ^^ ^   "},
            "angle", new String[] {"vv    ", "######", "     #", "     #", "     #", "     #"},
            "té", new String[] {" vv    vv ", "##########", "    #     ", "    #     ", "    #     ", "    #     "},
            "croix", new String[] {"    #    ", "vvv #    ", "#########", "^^^ #    ", "    #    ", "    #    "},
            "deux allées", new String[] {"vvvv        ", "############", "   #    #   ", "   #    #   ", "   #    #   ", "   #    #   "},
            "boucle", new String[] {" vvvvvv ", "########", "#      #", "#      #", "########"});

    private static final class Bot {
        final UUID id;
        final Cell home;
        Cell at, goal;
        List<Cell> path = List.of();
        int index;
        long next, busyUntil;
        int done;
        long lastDone;

        Bot(UUID id, Cell home) {
            this.id = id;
            this.home = at = home;
        }

        boolean rolling() {
            return index < path.size() - 1;
        }
    }

    private static void play(String name, int robots, long seed) {
        String[] map = MAPS.get(name);
        Set<Cell> cells = new HashSet<>();
        Map<Cell, Cell> docks = new HashMap<>();
        for (int z = 0; z < map.length; z++) {
            for (int x = 0; x < map[z].length(); x++) {
                Cell c = new Cell(x, 0, z);
                switch (map[z].charAt(x)) {
                    case '#' -> cells.add(c);
                    case 'v' -> docks.put(c, new Cell(x, 0, z + 1));
                    case '^' -> docks.put(c, new Cell(x, 0, z - 1));
                    default -> {}
                }
            }
        }
        RailMap rails = new RailMap(cells, docks);
        Random r = new Random(seed);
        List<Cell> goals = cells.stream().sorted(java.util.Comparator.comparingInt(c -> c.x() * 100 + c.z())).toList();
        List<Cell> homes = new ArrayList<>(docks.keySet().stream().sorted(java.util.Comparator.comparingInt(c -> c.x() * 100 + c.z())).toList());
        java.util.Collections.shuffle(homes, r);
        List<Bot> bots = new ArrayList<>();
        Traffic traffic = new Traffic();
        for (Cell h : homes.subList(0, Math.min(robots, homes.size()))) {
            Bot b = new Bot(new UUID(seed, bots.size()), h);
            bots.add(b);
            traffic.put(b.id, h, h);
        }
        String where = name + ", " + bots.size() + " robots, graine " + seed;
        for (long now = 1; now <= 20_000; now++) {
            for (Bot b : bots) {
                if (b.rolling()) {
                    if (now >= b.next) {
                        b.index++;
                        b.at = b.path.get(b.index);
                        b.next = now + STEP;
                        traffic.hold(b.id, b.path.subList(b.index, b.path.size()));
                    }
                    continue;
                }
                if (now < b.busyUntil) {
                    continue;
                }
                if (b.goal != null && b.at.equals(b.goal)) {
                    b.goal = null;
                    b.done++;
                    b.lastDone = now;
                    b.busyUntil = now + WORK;
                    traffic.content(b.id);
                    continue;
                }
                if (b.goal == null && r.nextInt(3) == 0) {
                    b.goal = goals.get(r.nextInt(goals.size()));
                    b.lastDone = now;
                }
                Cell to = b.goal == null ? b.home : b.goal;
                if (!b.at.equals(to)) {
                    start(b, traffic.ask(rails, b.id, to, now), now);
                }
            }
            if (now % 5 == 0) {
                long t = now;
                List<UUID> free = bots.stream().filter(b -> !b.rolling() && t >= b.busyUntil)
                        .sorted(java.util.Comparator.comparing((Bot b) -> b.goal != null)).map(b -> b.id).toList();
                Map<UUID, List<Cell>> aside = traffic.untangle(rails, free, now);
                bots.stream().filter(b -> aside.containsKey(b.id)).forEach(b -> start(b, aside.get(b.id), t));
            }
            Set<Cell> used = new HashSet<>();
            for (Bot b : bots) {
                assertTrue(used.add(b.at), where + " : deux robots en " + b.at + " au tick " + now);
                assertEquals(b.id, traffic.holder(b.at), where + " : case non tenue");
                assertTrue(b.goal == null || now - b.lastDone < FROZEN, where + " : robot figé au tick " + now + " en " + b.at + " vers " + b.goal);
            }
        }
        assertEquals(0, traffic.forced(), where + " : dernier recours utilisé");
        assertTrue(bots.stream().allMatch(b -> b.done >= 5), where + " : " + bots.stream().map(b -> b.done).toList());
    }

    private static void start(Bot b, List<Cell> path, long now) {
        if (path.size() > 1) {
            b.path = path;
            b.index = 0;
            b.next = now + STEP;
        }
    }

    @Test
    void jamaisDeuxRobotsDansUneCaseNiUnRobotFige() {
        List<String> bad = new ArrayList<>();
        int games = 0;
        for (String map : MAPS.keySet().stream().sorted().toList()) {
            for (int robots = 1; robots <= 8; robots++) {
                for (long seed = 0; seed < 6; seed++) {
                    games++;
                    try {
                        play(map, robots, seed);
                    } catch (AssertionError e) {
                        bad.add(e.getMessage());
                    }
                }
            }
        }
        assertTrue(bad.isEmpty(), bad.size() + " parties ratées sur " + games + " :\n" + String.join("\n", bad.subList(0, Math.min(25, bad.size()))));
    }
}
