package br.com.formigueiroldz;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.io.File;
import java.io.FileInputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

final class GameEngine {
    static final int SLOT_COUNT = 5;
    static final int OPTION_COUNT = 9;
    static final int COLOR_COUNT = 8;
    static final int BLACK_COLOR = 8;
    static final int[][] COLORS = {
        {0xFFE93488, 0xFF9C245C}, {0xFF13AFC2, 0xFF087A8A},
        {0xFFBCD33C, 0xFF72831B}, {0xFFF2A63B, 0xFF9E5D13},
        {0xFF9569C8, 0xFF5A3E86}, {0xFFF3D44F, 0xFF9E8010},
        {0xFF4EAA66, 0xFF28653A}, {0xFF486EAD, 0xFF2B426B}, {0xFF101619, 0xFF030607}
    };
    static final String[] COLOR_NAMES = {"rosa", "ciano", "lima", "laranja", "roxo", "amarelo", "folha", "azul", "preto"};
    private static final int MAX_ANTS_PER_GROUP = 30;
    private static final String SAVE_KEY = "run_json";
    private static final int[] OUTSIDE_DR = {-1, 1, 0, 0};
    private static final int[] OUTSIDE_DC = {0, 0, -1, 1};
    private final SharedPreferences prefs;
    private final File downloadedPack;
    private final List<Figure> downloadedFigures = new ArrayList<>();
    private final Random random = new Random();
    private Cell[][] board;
    private boolean[][] outsideCache;
    private int[] outsideQueue;
    private int[] outsideParent;
    private int[] outsideDistance;
    private boolean outsideDirty = true;
    private int remainingCells;
    private boolean[] outlineAlive = new boolean[0];
    private int outlineRemaining;
    private int boardRevision;
    private final Group[] options = new Group[OPTION_COUNT];
    private final Group[] slots = new Group[SLOT_COUNT];
    private final List<Group> queue = new ArrayList<>();
    private final List<String> figureBag = new ArrayList<>();
    private String figureName = "Maçã";
    private int cleaned;
    private int best;
    private int level;
    private Phase phase = Phase.HOME;
    private long celebrationEndsAt;

    enum Phase { HOME, PLAYING, CELEBRATE, GAME_OVER }

    static final class Group {
        final int color;
        final int total;
        int remaining;
        Group(int color, int total, int remaining) {
            this.color = color;
            this.total = total;
            this.remaining = remaining;
        }
    }

    static final class Cell {
        final int color;
        boolean alive;
        Cell(int color) { this.color = color; this.alive = color >= 0; }
    }

    private static final class Figure {
        final String name;
        final String[] rows;
        Figure(String name, String... rows) { this.name = name; this.rows = rows; }
        int colorKinds() {
            boolean[] seen = new boolean[8];
            for (String row : rows) for (char ch : row.toCharArray()) if (ch >= 'A' && ch <= 'H') seen[ch - 'A'] = true;
            int n = 0; for (boolean b : seen) if (b) n++; return n;
        }
    }

    private static final Figure[] FIGURES = {
        new Figure("Maçã",
            ".......DG.......", ".......DGGGG....", "......DGGGG.....", "....AAA.AAAA....",
            "..AFAAAAAAAAAA..", ".AFAAAAAAAAAAAA.", ".AFAAAAAAAAAAAA.", ".AAAAAAAAAAAAAA.",
            ".AAAAAAAAAAAAAA.", "..AAAAAAAAAAAA..", "...AAAAAAAAAA...", "....AAA..AAA...."),
        new Figure("Peixe",
            ".....BBB.........", "...BBBBBBB.....D.", "..BBBBBBBBBB..DD.", "..BFHBBBBBBBBBDD.",
            ".BBHHBBBBBBBBBDD.", ".BBBBBBBBBBBBBD..", "..BBBBBBBBBB..DD.", "...BBBBBBB.....D.", ".....BBB........."),
        new Figure("Besouro",
            "....H......H....", ".....H....H.....", "......HHHH......", ".....HFFHFH.....",
            "......HHHH......", "...H.AAHAAA.H...", "....HAAHAAAH....", "..HHAAEHAAEHH...",
            "....AAAHAAAA....", "...HAAAHAAAAH...", "..H.AAEHEAA..H..", ".....AAHAA......", "......AAA......."),
        new Figure("Casa",
            "..........DDD...", ".......E..DDD...", "......EEE.DDD...", ".....EEEEEDDD...",
            "....EEEEEEEEE...", "...EEEEEEEEEEE..", "..EEEEEEEEEEEEE.", ".EEEEEEEEEEEEEEE", "..FFFFFFFFFFFFF.",
            "..FBBBFFFBBBFFF.", "..FBBBFFFBBBFFF.", "..FFFFFFFFFFFFF.", "..FFFFDDDDDFFFF.", "..FFFFDDFDDFFFF.", "..FFFFDDDDDFFFF."),
        new Figure("Flor",
            "......AAAA......", "....AAAAAAAA....", "...AAAAFFAAAA...", "..AAAAFFFFAAAA..",
            "...AAAAFFAAAA...", "....AAAAAAAA....", "......AGGA......", ".......GG.......",
            "...CC..GG..CC...", "...CCCCGGCCCC...", "....CCCGGCCC....", ".......GG.......",
            ".....DDDDDD.....", "......DDDD......", "......DDDD......"),
        new Figure("Coruja",
            ".HH..........HH.", ".HHHH......HHHH.", ".HEDHHHHHHHEDHH.", ".HEEEHHHHEEEEHH.",
            ".HEFFHEEHEFFEH..", "..EFHFEHEFHFE...", "..EFFFEHEFFFE...", "...EEEDEDEEE....",
            "...HHHDDHHH.....", "..HHEEEEEEHH....", "..HHEBAABEHHA...", "..HHEABBAEHH....",
            "...HEBAABEH.....", "....HEEEEH......", "...DDD..DDD....."),
        new Figure("Veleiro",
            ".......H........", "......GH........", ".....GGH..E.....", "....GGGH..EE....",
            "...GGGGH..EEE...", "..CCGGGH..EEEE..", ".CCCCGGH..EEEEE.", ".......H........",
            "DDDDDDDDDDDDDDDD", ".DDDDDDDDDDDDDD.", "..FFFFFFFFFFFF..", "....BBBBBBBB...."),
        new Figure("Borboleta",
            ".....H....H.....", "......H..H......", "..AAA..HH..AAA..", ".AADDD.HH.DDDAA.",
            "AADFFDDHHDDFFDAA", "ADFFBDDHHDDBFFDA", "AADDDDAHHAADDDDA", "..EEAAAHHAAAEE..",
            ".EEBBBEHHEBBBEE.", "EEBBCEEHHEECBBEE", ".EECCGEHHEGCCEE.", "..EEGEE..EEGEE..", "...EEE....EEE...")
    };

    GameEngine(Context context) {
        prefs = context.getSharedPreferences("formigueiro", Context.MODE_PRIVATE);
        downloadedPack = new File(context.getFilesDir(), "figures.json");
        best = prefs.getInt("best", 0);
        reloadDownloadedFigures();
    }

    Phase getPhase() { return phase; }
    int getCleaned() { return cleaned; }
    int getBest() { return best; }
    int getRows() { return board == null ? 0 : board.length; }
    int getCols() { return board == null || board.length == 0 ? 0 : board[0].length; }
    String getFigureName() { return figureName; }
    int getLevel() { return level; }
    Group getOption(int index) { return index < 0 || index >= options.length ? null : options[index]; }
    Group getSlot(int index) { return index < 0 || index >= slots.length ? null : slots[index]; }
    int getCellColor(int row, int col) { return board[row][col].color; }
    boolean isCellAlive(int row, int col) { return board[row][col].alive; }
    boolean hasSavedRun() { return prefs.contains(SAVE_KEY); }
    void reloadDownloadedFigures() {
        downloadedFigures.clear();
        if (!downloadedPack.isFile()) return;
        try (FileInputStream stream = new FileInputStream(downloadedPack)) {
            byte[] bytes = new byte[(int) Math.min(downloadedPack.length(), 512_000)];
            int length = stream.read(bytes);
            if (length <= 0) return;
            JSONObject root = new JSONObject(new String(bytes, 0, length, java.nio.charset.StandardCharsets.UTF_8));
            JSONArray figures = root.getJSONArray("figures");
            for (int i = 0; i < figures.length() && downloadedFigures.size() < 100; i++) {
                JSONObject item = figures.getJSONObject(i);
                String name = item.optString("name", "Figura nova");
                JSONArray rowData = item.getJSONArray("rows");
                if (rowData.length() < 4 || rowData.length() > 30) continue;
                String[] rows = new String[rowData.length()];
                int maxWidth = 0;
                for (int r = 0; r < rowData.length(); r++) {
                    rows[r] = rowData.getString(r); maxWidth = Math.max(maxWidth, rows[r].length());
                    if (rows[r].length() > 30 || !rows[r].matches("[.A-H]+")) { rows = null; break; }
                }
                if (rows != null && maxWidth >= 4) {
                    Figure figure = new Figure(name, rows);
                    if (figure.colorKinds() >= 3) downloadedFigures.add(figure);
                }
            }
        } catch (Exception ignored) { downloadedFigures.clear(); }
    }
    int getRemainingCells() {
        return remainingCells;
    }
    int getTotalRemaining() { return remainingCells + outlineRemaining; }
    int getOutlineRemaining() { return outlineRemaining; }
    int getOutlineSegmentCount() { return outlineAlive.length; }
    boolean isOutlineSegmentAlive(int index) { return index >= 0 && index < outlineAlive.length && outlineAlive[index]; }
    int getBoardRevision() { return boardRevision; }

    void newRun() {
        cleaned = 0;
        level = 0;
        figureBag.clear();
        figureName = "";
        startFigure();
        phase = Phase.PLAYING;
        save();
    }

    void resumeRun() {
        String raw = prefs.getString(SAVE_KEY, null);
        if (raw == null || !restore(raw)) newRun();
        else { phase = Phase.PLAYING; save(); }
    }

    void saveCurrentRun() { save(); }

    void showHome() { phase = Phase.HOME; }

    boolean chooseOption(int index) {
        // Only the three cards in the first row can be selected. Each column
        // advances independently so the planned safe sequence stays intact.
        if (phase != Phase.PLAYING || index < 0 || index >= 3 || options[index] == null) return false;
        int free = -1;
        for (int i = 0; i < slots.length; i++) if (slots[i] == null) { free = i; break; }
        if (free < 0) return false;
        slots[free] = options[index];
        int column = index;
        for (int row = 0; row < 2; row++) options[row * 3 + column] = options[(row + 1) * 3 + column];
        options[6 + column] = queue.isEmpty() ? null : queue.remove(0);
        save();
        return true;
    }

    boolean allGroupsPlaced() {
        if (!queue.isEmpty()) return false;
        for (Group group : options) if (group != null) return false;
        for (Group group : slots) if (group != null) return true;
        return false;
    }

    void tick() {
        if (phase == Phase.CELEBRATE) {
            if (SystemClock.uptimeMillis() >= celebrationEndsAt) {
                level++;
                startFigure();
                phase = Phase.PLAYING;
                save();
            }
            return;
        }
        if (phase != Phase.PLAYING) return;
    }

    int exposedCell(int color) { return findExposed(color); }

    int[] exposedCells(int color) {
        if (board == null) return new int[0];
        boolean[][] outside = outsideEmpty();
        int[] found = new int[getRows() * getCols()];
        int count = 0;
        for (int row = 0; row < getRows(); row++) for (int col = 0; col < getCols(); col++) {
            Cell cell = board[row][col];
            if (cell.alive && cell.color == color && (outside[row][col + 1] || outside[row + 2][col + 1]
                    || outside[row + 1][col] || outside[row + 1][col + 2])) found[count++] = row * getCols() + col;
        }
        return java.util.Arrays.copyOf(found, count);
    }

    int nextExposedCell(int color, boolean[] reserved) {
        if (board == null) return -1;
        if (color == BLACK_COLOR) {
            int base = getRows() * getCols();
            for (int i = 0; i < outlineAlive.length; i++) {
                int target = base + i;
                if (outlineAlive[i] && (reserved == null || target >= reserved.length || !reserved[target])) return target;
            }
            return -1;
        }
        boolean[][] outside = outsideEmpty();
        for (int row = 0; row < getRows(); row++) for (int col = 0; col < getCols(); col++) {
            int index = row * getCols() + col;
            Cell cell = board[row][col];
            if (cell.alive && cell.color == color && (reserved == null || index >= reserved.length || !reserved[index])
                    && (outside[row][col + 1] || outside[row + 2][col + 1]
                    || outside[row + 1][col] || outside[row + 1][col + 2])) return index;
        }
        return -1;
    }

    // Fills a reusable route, ordered from the nearest outer border cell to
    // an empty cell beside the target. Every point is verified to be clear.
    int fillApproachRoute(int cellIndex, int[] route) {
        if (board == null || cellIndex < 0) return 0;
        boolean[][] outside = outsideEmpty();
        int rows = getRows(), cols = getCols(), h = rows + 2, w = cols + 2, count = h * w;
        if (outsideParent == null || outsideParent.length != count) {
            outsideParent = new int[count];
            outsideDistance = new int[count];
            outsideQueue = new int[count];
        }
        Arrays.fill(outsideParent, -1);
        Arrays.fill(outsideDistance, -1);
        int tail = 0;
        for (int c = 0; c < w; c++) {
            int top = c, bottom = (h - 1) * w + c;
            outsideParent[top] = top; outsideDistance[top] = 0; outsideQueue[tail++] = top;
            if (bottom != top) { outsideParent[bottom] = bottom; outsideDistance[bottom] = 0; outsideQueue[tail++] = bottom; }
        }
        for (int r = 1; r < h - 1; r++) {
            int left = r * w, right = left + w - 1;
            outsideParent[left] = left; outsideDistance[left] = 0; outsideQueue[tail++] = left;
            outsideParent[right] = right; outsideDistance[right] = 0; outsideQueue[tail++] = right;
        }
        int head = 0;
        while (head < tail) {
            int pos = outsideQueue[head++], r = pos / w, c = pos % w;
            for (int d = 0; d < 4; d++) {
                int nr = r + OUTSIDE_DR[d], nc = c + OUTSIDE_DC[d];
                if (nr < 0 || nr >= h || nc < 0 || nc >= w || !outside[nr][nc]) continue;
                int next = nr * w + nc;
                if (outsideParent[next] >= 0) continue;
                outsideParent[next] = pos;
                outsideDistance[next] = outsideDistance[pos] + 1;
                outsideQueue[tail++] = next;
            }
        }
        int target = -1, bestDistance = Integer.MAX_VALUE;
        int tileCount = rows * cols;
        if (cellIndex >= tileCount) {
            int edge = cellIndex - tileCount, row = edge / 4 / cols, col = edge / 4 % cols, side = edge % 4;
            int neighbor = side == 0 ? row * w + col + 1 : side == 1 ? (row + 1) * w + col + 2
                : side == 2 ? (row + 2) * w + col + 1 : (row + 1) * w + col;
            if (edge < 0 || edge >= outlineAlive.length || !outlineAlive[edge]) return 0;
            target = neighbor; bestDistance = outsideDistance[neighbor];
        } else {
            int row = cellIndex / cols, col = cellIndex % cols;
            int neighbor = row * w + col + 1;
            if (outsideDistance[neighbor] >= 0 && outsideDistance[neighbor] < bestDistance) { target = neighbor; bestDistance = outsideDistance[neighbor]; }
            neighbor = (row + 1) * w + col + 2;
            if (outsideDistance[neighbor] >= 0 && outsideDistance[neighbor] < bestDistance) { target = neighbor; bestDistance = outsideDistance[neighbor]; }
            neighbor = (row + 2) * w + col + 1;
            if (outsideDistance[neighbor] >= 0 && outsideDistance[neighbor] < bestDistance) { target = neighbor; bestDistance = outsideDistance[neighbor]; }
            neighbor = (row + 1) * w + col;
            if (outsideDistance[neighbor] >= 0 && outsideDistance[neighbor] < bestDistance) { target = neighbor; bestDistance = outsideDistance[neighbor]; }
        }
        if (target < 0 || bestDistance < 0 || route == null || route.length < bestDistance + 1) return 0;
        int routeCount = 0, cursor = target;
        while (true) {
            route[routeCount++] = cursor;
            int parent = outsideParent[cursor];
            if (parent == cursor) break;
            cursor = parent;
        }
        for (int i = 0, j = routeCount - 1; i < j; i++, j--) {
            int temp = route[i]; route[i] = route[j]; route[j] = temp;
        }
        return routeCount;
    }

    boolean cellIsExposed(int index, int color) {
        if (board == null || index < 0) return false;
        if (color == BLACK_COLOR) {
            int edge = index - getRows() * getCols();
            return outlineRemaining > 0 && edge >= 0 && edge < outlineAlive.length && outlineAlive[edge];
        }
        if (index >= getRows() * getCols()) return false;
        int cols = getCols();
        int row = index / cols, col = index % cols;
        Cell cell = board[row][col];
        if (!cell.alive || cell.color != color) return false;
        boolean[][] outside = outsideEmpty();
        return outside[row][col + 1] || outside[row + 2][col + 1]
            || outside[row + 1][col] || outside[row + 1][col + 2];
    }

    boolean collectCell(int slotIndex, int cellIndex) {
        if (phase != Phase.PLAYING || slotIndex < 0 || slotIndex >= slots.length) return false;
        Group group = slots[slotIndex];
        if (group == null || !cellIsExposed(cellIndex, group.color)) return false;
        if (group.color == BLACK_COLOR) {
            int edge = cellIndex - getRows() * getCols();
            outlineAlive[edge] = false;
            outlineRemaining--;
        } else {
            int cols = getCols();
            board[cellIndex / cols][cellIndex % cols].alive = false;
            remainingCells--;
            outsideDirty = true;
        }
        group.remaining--;
        if (group.remaining <= 0) slots[slotIndex] = null;
        return true;
    }

    void finishFigure() {
        if (phase != Phase.PLAYING || getTotalRemaining() != 0) return;
        cleaned++;
        if (cleaned > best) {
            best = cleaned;
            prefs.edit().putInt("best", best).apply();
        }
        phase = Phase.CELEBRATE;
        celebrationEndsAt = SystemClock.uptimeMillis() + 3600;
        prefs.edit().remove(SAVE_KEY).apply();
    }

    void checkGameOver() {
        if (phase == Phase.PLAYING && getTotalRemaining() > 0 && allSlotsFull() && !anySlotCanMove()) {
            phase = Phase.GAME_OVER;
            prefs.edit().remove(SAVE_KEY).apply();
        }
    }

    private boolean allSlotsFull() {
        for (Group group : slots) if (group == null) return false;
        return true;
    }

    private boolean anySlotCanMove() {
        for (Group group : slots) if (group != null && group.color == BLACK_COLOR && outlineRemaining > 0) return true;
        boolean[][] outside = outsideEmpty();
        for (Group group : slots) {
            if (group == null || group.color == BLACK_COLOR) continue;
            for (int r = 0; r < getRows(); r++) for (int c = 0; c < getCols(); c++) {
                Cell cell = board[r][c];
                if (cell.alive && cell.color == group.color && (outside[r][c + 1] || outside[r + 2][c + 1]
                        || outside[r + 1][c] || outside[r + 1][c + 2])) return true;
            }
        }
        return false;
    }

    private void startFigure() {
        int colorsNeeded = Math.min(COLOR_COUNT, 3 + Math.min(5, level / 3) + random.nextInt(2));
        Figure figure = takeNextFigure(colorsNeeded);
        figureName = figure.name;
        // Keep even late-game pictures legible. The new templates already
        // contain 80–160 removable tiles; doubling the grid made symbols tiny.
        int scale = 1;
        int rows = figure.rows.length * scale;
        int cols = 0;
        for (String row : figure.rows) cols = Math.max(cols, row.length() * scale);
        board = new Cell[rows][cols];
        remainingCells = 0;
        for (int r = 0; r < rows; r++) {
            String row = figure.rows[r / scale];
            for (int c = 0; c < cols; c++) {
                char letter = c / scale < row.length() ? row.charAt(c / scale) : '.';
                // Figure letters now keep a stable palette mapping. The roof,
                // leaf, windows and similar parts no longer collapse together.
                int color = letter >= 'A' && letter <= 'H' ? letter - 'A' : -1;
                board[r][c] = new Cell(color);
                if (color >= 0) remainingCells++;
            }
        }
        outsideCache = null;
        outsideDirty = true;
        addIsolatedTiles();
        boardRevision++;
        createOutline();
        List<Group> blackGroups = new ArrayList<>();
        addOutlineGroups(blackGroups);
        List<Group> colorGroups = buildSafePlan();
        queue.clear();
        queue.addAll(mixGroups(colorGroups, blackGroups));
        for (int i = 0; i < options.length; i++) options[i] = queue.isEmpty() ? null : queue.remove(0);
        for (int i = 0; i < slots.length; i++) slots[i] = null;
    }

    private Figure takeNextFigure(int colorsNeeded) {
        java.util.LinkedHashMap<String, Figure> catalog = new java.util.LinkedHashMap<>();
        for (Figure figure : FIGURES) catalog.put(figure.name, figure);
        for (Figure figure : downloadedFigures) if (!catalog.containsKey(figure.name)) catalog.put(figure.name, figure);
        for (int i = figureBag.size() - 1; i >= 0; i--)
            if (!catalog.containsKey(figureBag.get(i))) figureBag.remove(i);
        if (figureBag.isEmpty()) {
            figureBag.addAll(catalog.keySet());
            java.util.Collections.shuffle(figureBag, random);
            if (figureBag.size() > 1 && figureBag.get(0).equals(figureName))
                java.util.Collections.swap(figureBag, 0, 1);
        }
        // Prefer a figure near the desired number of colors while retaining every
        // other figure for this cycle.
        int bestDistance = Integer.MAX_VALUE;
        for (String name : figureBag) {
            if (figureBag.size() > 1 && name.equals(figureName)) continue;
            bestDistance = Math.min(bestDistance, Math.abs(catalog.get(name).colorKinds() - colorsNeeded));
        }
        List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i < figureBag.size(); i++) {
            Figure figure = catalog.get(figureBag.get(i));
            if (figureBag.size() > 1 && figure.name.equals(figureName)) continue;
            if (Math.abs(figure.colorKinds() - colorsNeeded) == bestDistance) candidates.add(i);
        }
        int index = candidates.get(random.nextInt(candidates.size()));
        return catalog.get(figureBag.remove(index));
    }

    private void addOutlineGroups(List<Group> destination) {
        int remaining = outlineRemaining;
        while (remaining > 0) {
            int count = Math.min(remaining, 5 + random.nextInt(10));
            destination.add(new Group(BLACK_COLOR, count, count));
            remaining -= count;
        }
    }

    // Preserve the winning order of colored groups while distributing the outline
    // groups throughout it. A player can always follow this order one at a time.
    private List<Group> mixGroups(List<Group> colors, List<Group> blacks) {
        List<Group> mixed = new ArrayList<>(colors.size() + blacks.size());
        int color = 0, black = 0;
        while (color < colors.size() || black < blacks.size()) {
            int colorsLeft = colors.size() - color, blacksLeft = blacks.size() - black;
            if (blacksLeft > 0 && (colorsLeft == 0 || random.nextInt(colorsLeft + blacksLeft) < blacksLeft))
                mixed.add(blacks.get(black++));
            else mixed.add(colors.get(color++));
        }
        return mixed;
    }

    private void addIsolatedTiles() {
        int rows = getRows(), cols = getCols();
        boolean[] used = new boolean[COLOR_COUNT];
        for (Cell[] row : board) for (Cell cell : row) if (cell.alive) used[cell.color] = true;
        List<Integer> colors = new ArrayList<>(), positions = new ArrayList<>();
        for (int c = 0; c < used.length; c++) if (used[c]) colors.add(c);
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            if (board[r][c].alive) continue;
            boolean adjacent = false, nearby = false;
            for (int dr = -2; dr <= 2; dr++) for (int dc = -2; dc <= 2; dc++) {
                int nr = r + dr, nc = c + dc, distance = Math.abs(dr) + Math.abs(dc);
                if (nr < 0 || nr >= rows || nc < 0 || nc >= cols || !board[nr][nc].alive) continue;
                if (distance <= 1) adjacent = true;
                if (distance == 2) nearby = true;
            }
            if (!adjacent && nearby) positions.add(r * cols + c);
        }
        java.util.Collections.shuffle(positions, random);
        int limit = Math.min(8, 2 + level / 2), added = 0;
        for (int position : positions) {
            if (added >= limit || colors.isEmpty()) break;
            int r = position / cols, c = position % cols;
            boolean adjacent = false;
            for (int d = 0; d < 4; d++) {
                int nr = r + OUTSIDE_DR[d], nc = c + OUTSIDE_DC[d];
                if (nr >= 0 && nr < rows && nc >= 0 && nc < cols && board[nr][nc].alive) adjacent = true;
            }
            if (adjacent) continue;
            board[r][c] = new Cell(colors.get(random.nextInt(colors.size())));
            remainingCells++;
            added++;
        }
        outsideDirty = true;
    }

    private void createOutline() {
        int rows = getRows(), cols = getCols();
        outlineAlive = new boolean[rows * cols * 4];
        outlineRemaining = 0;
        boolean[][] outside = outsideEmpty();
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            if (!board[r][c].alive) continue;
            int base = (r * cols + c) * 4;
            if (outside[r][c + 1]) { outlineAlive[base] = true; outlineRemaining++; }
            if (outside[r + 1][c + 2]) { outlineAlive[base + 1] = true; outlineRemaining++; }
            if (outside[r + 2][c + 1]) { outlineAlive[base + 2] = true; outlineRemaining++; }
            if (outside[r + 1][c]) { outlineAlive[base + 3] = true; outlineRemaining++; }
        }
    }

    private int getLiveOutlineCount() {
        int count = 0;
        for (boolean alive : outlineAlive) if (alive) count++;
        return count;
    }

    private List<Group> buildSafePlan() {
        Cell[][] original = copyBoard(board);
        int originalRemaining = remainingCells;
        List<Group> plan = new ArrayList<>();
        while (getRemainingCells() > 0) {
            boolean[] available = exposedColors();
            List<Integer> choices = new ArrayList<>();
            for (int i = 0; i < available.length; i++) if (available[i]) choices.add(i);
            if (choices.isEmpty()) break;
            int color = choices.get(random.nextInt(choices.size()));
            int count = 0;
            int typicalLimit = Math.max(5, 18 - Math.min(13, level));
            int max = 1 + random.nextInt(random.nextInt(5) == 0 ? MAX_ANTS_PER_GROUP : typicalLimit);
            while (count < max) {
                int found = findExposed(color);
                if (found < 0) break;
                board[found / getCols()][found % getCols()].alive = false;
                remainingCells--;
                outsideDirty = true;
                count++;
            }
            if (count > 0) plan.add(new Group(color, count, count));
        }
        board = original;
        remainingCells = originalRemaining;
        outsideCache = null;
        outsideDirty = true;
        return plan;
    }

    private Cell[][] copyBoard(Cell[][] source) {
        Cell[][] copy = new Cell[source.length][];
        for (int r = 0; r < source.length; r++) {
            copy[r] = new Cell[source[r].length];
            for (int c = 0; c < source[r].length; c++) {
                copy[r][c] = new Cell(source[r][c].alive ? source[r][c].color : -1);
            }
        }
        return copy;
    }

    private boolean[] exposedColors() {
        boolean[] result = new boolean[COLOR_COUNT + 1];
        if (board == null) return result;
        boolean[][] outside = outsideEmpty();
        for (int r = 0; r < getRows(); r++) for (int c = 0; c < getCols(); c++) {
            Cell cell = board[r][c];
            if (!cell.alive) continue;
            if (outside[r][c + 1] || outside[r + 2][c + 1] || outside[r + 1][c] || outside[r + 1][c + 2]) result[cell.color] = true;
        }
        return result;
    }

    private int findExposed(int color) {
        if (board == null) return -1;
        boolean[][] outside = outsideEmpty();
        for (int r = 0; r < getRows(); r++) for (int c = 0; c < getCols(); c++) {
            Cell cell = board[r][c];
            if (cell.alive && cell.color == color && (outside[r][c + 1] || outside[r + 2][c + 1] || outside[r + 1][c] || outside[r + 1][c + 2])) return r * getCols() + c;
        }
        return -1;
    }

    private boolean[][] outsideEmpty() {
        if (!outsideDirty && outsideCache != null) return outsideCache;
        int h = getRows() + 2, w = getCols() + 2;
        if (outsideCache == null || outsideCache.length != h || outsideCache[0].length != w) {
            outsideCache = new boolean[h][w];
            outsideQueue = new int[h * w];
            outsideParent = new int[h * w];
            outsideDistance = new int[h * w];
        } else {
            for (boolean[] row : outsideCache) Arrays.fill(row, false);
        }
        int head = 0, tail = 0;
        outsideQueue[tail++] = 0; outsideCache[0][0] = true;
        while (head < tail) {
            int pos = outsideQueue[head++], r = pos / w, c = pos % w;
            for (int i = 0; i < 4; i++) {
                int nr = r + OUTSIDE_DR[i], nc = c + OUTSIDE_DC[i];
                if (nr < 0 || nr >= h || nc < 0 || nc >= w || outsideCache[nr][nc]) continue;
                boolean empty = nr == 0 || nc == 0 || nr == h - 1 || nc == w - 1 || !board[nr - 1][nc - 1].alive;
                if (empty) {
                    outsideCache[nr][nc] = true;
                    outsideQueue[tail++] = nr * w + nc;
                }
            }
        }
        outsideDirty = false;
        return outsideCache;
    }

    private void save() {
        if (phase != Phase.PLAYING || board == null) return;
        try {
            JSONObject root = new JSONObject();
            root.put("rules_version", 2);
            root.put("cleaned", cleaned); root.put("level", level); root.put("figure", figureName);
            JSONArray remainingFigures = new JSONArray();
            for (String name : figureBag) remainingFigures.put(name);
            root.put("figure_bag", remainingFigures);
            JSONArray rows = new JSONArray();
            for (Cell[] row : board) {
                JSONArray line = new JSONArray();
                for (Cell cell : row) line.put(cell.alive ? cell.color : -1);
                rows.put(line);
            }
            root.put("board", rows);
            root.put("outline_remaining", outlineRemaining);
            StringBuilder outline = new StringBuilder(outlineAlive.length);
            for (boolean alive : outlineAlive) outline.append(alive ? '1' : '0');
            root.put("outline_bits", outline.toString());
            root.put("queue", writeGroups(queue));
            root.put("options", writeGroupArray(options));
            root.put("slots", writeGroupArray(slots));
            prefs.edit().putString(SAVE_KEY, root.toString()).apply();
        } catch (Exception ignored) { }
    }

    private JSONArray writeGroups(List<Group> groups) throws Exception {
        JSONArray result = new JSONArray();
        for (Group group : groups) result.put(writeGroup(group));
        return result;
    }

    private JSONArray writeGroupArray(Group[] groups) throws Exception {
        JSONArray result = new JSONArray();
        for (Group group : groups) result.put(group == null ? JSONObject.NULL : writeGroup(group));
        return result;
    }

    private JSONObject writeGroup(Group group) throws Exception {
        JSONObject item = new JSONObject();
        item.put("color", group.color); item.put("total", group.total); item.put("remaining", group.remaining);
        return item;
    }

    private Group readGroup(Object value) throws Exception {
        if (value == null || value == JSONObject.NULL) return null;
        JSONObject item = (JSONObject) value;
        return new Group(item.getInt("color"), item.getInt("total"), item.getInt("remaining"));
    }

    private boolean restore(String raw) {
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray lines = root.getJSONArray("board");
            board = new Cell[lines.length()][];
            remainingCells = 0;
            for (int r = 0; r < lines.length(); r++) {
                JSONArray line = lines.getJSONArray(r); board[r] = new Cell[line.length()];
                for (int c = 0; c < line.length(); c++) {
                    int color = line.getInt(c); board[r][c] = new Cell(color);
                    if (color >= 0) remainingCells++;
                }
            }
            outsideCache = null; outsideDirty = true;
            boardRevision++;
            String savedOutline = root.optString("outline_bits", null);
            boolean legacyOutline = savedOutline == null;
            outlineAlive = new boolean[board.length * (board.length == 0 ? 0 : board[0].length) * 4];
            outlineRemaining = 0;
            if (savedOutline != null) {
                int limit = Math.min(outlineAlive.length, savedOutline.length());
                for (int i = 0; i < limit; i++) {
                    outlineAlive[i] = savedOutline.charAt(i) == '1';
                    if (outlineAlive[i]) outlineRemaining++;
                }
            }
            cleaned = root.getInt("cleaned"); level = root.getInt("level"); figureName = root.optString("figure", "Mosaico");
            figureBag.clear();
            JSONArray savedFigures = root.optJSONArray("figure_bag");
            if (savedFigures != null) {
                for (int i = 0; i < savedFigures.length(); i++) {
                    String name = savedFigures.optString(i, "");
                    if (!name.isEmpty() && !figureBag.contains(name)) figureBag.add(name);
                }
            } else {
                for (Figure figure : FIGURES) if (!figure.name.equals(figureName)) figureBag.add(figure.name);
                for (Figure figure : downloadedFigures)
                    if (!figure.name.equals(figureName) && !figureBag.contains(figure.name)) figureBag.add(figure.name);
            }
            queue.clear(); JSONArray savedQueue = root.getJSONArray("queue");
            for (int i = 0; i < savedQueue.length(); i++) queue.add(readGroup(savedQueue.get(i)));
            JSONArray savedOptions = root.getJSONArray("options");
            for (int i = 0; i < options.length; i++) options[i] = readGroup(savedOptions.get(i));
            JSONArray savedSlots = root.getJSONArray("slots");
            for (int i = 0; i < slots.length; i++) slots[i] = readGroup(savedSlots.get(i));
            if (legacyOutline && remainingCells > 0) {
                // Preserve every unfinished group when upgrading an older run.
                // Put them behind the new outline so no slot becomes trapped.
                List<Group> priorGroups = new ArrayList<>();
                for (int i = 0; i < slots.length; i++) {
                    if (slots[i] != null) priorGroups.add(slots[i]);
                    slots[i] = null;
                }
                for (Group group : options) if (group != null) priorGroups.add(group);
                priorGroups.addAll(queue);
                createOutline();
                queue.clear();
                addOutlineGroups(queue);
                queue.addAll(priorGroups);
                for (int i = 0; i < options.length; i++) options[i] = queue.isEmpty() ? null : queue.remove(0);
            }
            if (root.optInt("rules_version", 1) < 2) {
                List<Group> colors = new ArrayList<>(), blacks = new ArrayList<>();
                List<Group> pending = new ArrayList<>();
                for (Group group : options) if (group != null) pending.add(group);
                pending.addAll(queue);
                for (Group group : pending) {
                    if (group == null) continue;
                    if (group.color != BLACK_COLOR) colors.add(group);
                    else {
                        int left = group.remaining;
                        while (left > 0) {
                            int count = Math.min(left, 5 + random.nextInt(10));
                            blacks.add(new Group(BLACK_COLOR, count, count));
                            left -= count;
                        }
                    }
                }
                queue.clear();
                queue.addAll(mixGroups(colors, blacks));
                for (int i = 0; i < options.length; i++) options[i] = queue.isEmpty() ? null : queue.remove(0);
            }
            return true;
        } catch (Exception error) { return false; }
    }
}
