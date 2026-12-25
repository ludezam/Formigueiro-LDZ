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
    private static final String CHECKPOINT_KEY = "checkpoint_json";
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
    private boolean approachTreeValid;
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
    boolean hasSavedRun() { return prefs.contains(SAVE_KEY) || hasCheckpoint(); }
    boolean hasCurrentRun() { return prefs.contains(SAVE_KEY); }
    boolean hasCheckpoint() { return prefs.contains(CHECKPOINT_KEY); }
    int getCheckpoint() { return prefs.getInt("checkpoint_level", 0); }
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
        prefs.edit().remove(CHECKPOINT_KEY).remove("checkpoint_level").remove(SAVE_KEY).apply();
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
        if (raw == null && hasCheckpoint()) { resumeCheckpoint(); return; }
        if (raw == null || !restore(raw)) {
            if (hasCheckpoint()) resumeCheckpoint(); else newRun();
        }
        else { phase = Phase.PLAYING; save(); }
    }

    void resumeCheckpoint() {
        String raw = prefs.getString(CHECKPOINT_KEY, null);
        if (raw == null || !restore(raw)) { newRun(); return; }
        phase = Phase.PLAYING;
        save();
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
                phase = Phase.PLAYING;
                save();
            }
            return;
        }
        if (phase != Phase.PLAYING) return;
    }

    int exposedCell(int color) { return findExposed(color); }

    // Coordinates in the padded grid include one empty row/column around the board.
    private static final int[] SIDES = {0, 2, 3, 1};

    private boolean edgeAlive(int row, int col, int side) {
        if (row < 0 || row >= getRows() || col < 0 || col >= getCols()) return false;
        int index = (row * getCols() + col) * 4 + side;
        return index < outlineAlive.length && outlineAlive[index];
    }

    private boolean blockedBetween(int row, int col, int nextRow, int nextCol, int direction) {
        return edgeAlive(row - 1, col - 1, SIDES[direction])
            || edgeAlive(nextRow - 1, nextCol - 1, SIDES[direction ^ 1]);
    }

    private boolean coloredExposed(int row, int col, boolean[][] outside) {
        int r = row + 1, c = col + 1;
        for (int d = 0; d < 4; d++) {
            int nr = r + OUTSIDE_DR[d], nc = c + OUTSIDE_DC[d];
            if (outside[nr][nc] && !blockedBetween(r, c, nr, nc, d)) return true;
        }
        return false;
    }

    private boolean outlineExposed(int edge, boolean[][] outside) {
        int cell = edge / 4, side = edge % 4, cols = getCols();
        int r = cell / cols + 1, c = cell % cols + 1;
        int direction = side == 0 ? 0 : side == 1 ? 3 : side == 2 ? 1 : 2;
        return outside[r][c] || outside[r + OUTSIDE_DR[direction]][c + OUTSIDE_DC[direction]];
    }

    int[] exposedCells(int color) {
        if (board == null) return new int[0];
        boolean[][] outside = outsideEmpty();
        int[] found = new int[getRows() * getCols()];
        int count = 0;
        for (int row = 0; row < getRows(); row++) for (int col = 0; col < getCols(); col++) {
            Cell cell = board[row][col];
            if (cell.alive && cell.color == color && coloredExposed(row, col, outside))
                found[count++] = row * getCols() + col;
        }
        return java.util.Arrays.copyOf(found, count);
    }

    int nextExposedCell(int color, boolean[] reserved) {
        if (board == null) return -1;
        if (color == BLACK_COLOR) {
            boolean[][] outside = outsideEmpty();
            int base = getRows() * getCols();
            for (int i = 0; i < outlineAlive.length; i++) {
                int target = base + i;
                if (outlineAlive[i] && outlineExposed(i, outside)
                        && (reserved == null || target >= reserved.length || !reserved[target])) return target;
            }
            return -1;
        }
        boolean[][] outside = outsideEmpty();
        for (int row = 0; row < getRows(); row++) for (int col = 0; col < getCols(); col++) {
            int index = row * getCols() + col;
            Cell cell = board[row][col];
            if (cell.alive && cell.color == color && (reserved == null || index >= reserved.length || !reserved[index])
                    && coloredExposed(row, col, outside)) return index;
        }
        return -1;
    }

    // Fills a reusable route, ordered from the nearest outer border cell to
    // an empty cell beside the target. Every point is verified to be clear.
    int fillApproachRoute(int cellIndex, int[] route) {
        if (board == null || cellIndex < 0) return 0;
        boolean[][] outside = outsideEmpty();
        if (!approachTreeValid) rebuildApproachTree(outside);
        int cols = getCols(), w = cols + 2;
        int target = -1, bestDistance = Integer.MAX_VALUE;
        int tileCount = getRows() * cols;
        if (cellIndex >= tileCount) {
            int edge = cellIndex - tileCount;
            if (edge >= outlineAlive.length || !outlineAlive[edge]) return 0;
            int r = edge / 4 / cols + 1, c = edge / 4 % cols + 1, side = edge % 4;
            int direction = side == 0 ? 0 : side == 1 ? 3 : side == 2 ? 1 : 2;
            int owner = r * w + c, neighbor = (r + OUTSIDE_DR[direction]) * w + c + OUTSIDE_DC[direction];
            if (outsideDistance[owner] >= 0) { target = owner; bestDistance = outsideDistance[owner]; }
            if (outsideDistance[neighbor] >= 0 && outsideDistance[neighbor] < bestDistance) {
                target = neighbor; bestDistance = outsideDistance[neighbor];
            }
        } else {
            int r = cellIndex / cols + 1, c = cellIndex % cols + 1;
            for (int d = 0; d < 4; d++) {
                int nr = r + OUTSIDE_DR[d], nc = c + OUTSIDE_DC[d], neighbor = nr * w + nc;
                if (!blockedBetween(r, c, nr, nc, d) && outsideDistance[neighbor] >= 0
                        && outsideDistance[neighbor] < bestDistance) {
                    target = neighbor; bestDistance = outsideDistance[neighbor];
                }
            }
        }
        if (target < 0 || route == null || route.length < bestDistance + 1) return 0;
        int cursor = target;
        for (int i = bestDistance; i >= 0; i--) {
            route[i] = cursor;
            cursor = outsideParent[cursor];
        }
        return bestDistance + 1;
    }

    private void rebuildApproachTree(boolean[][] outside) {
        int h = outside.length, w = outside[0].length, count = h * w;
        if (outsideParent == null || outsideParent.length != count) {
            outsideParent = new int[count];
            outsideDistance = new int[count];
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
                if (nr < 0 || nr >= h || nc < 0 || nc >= w || !outside[nr][nc]
                        || blockedBetween(r, c, nr, nc, d)) continue;
                int next = nr * w + nc;
                if (outsideParent[next] >= 0) continue;
                outsideParent[next] = pos;
                outsideDistance[next] = outsideDistance[pos] + 1;
                outsideQueue[tail++] = next;
            }
        }
        approachTreeValid = true;
    }

    boolean cellIsExposed(int index, int color) {
        if (board == null || index < 0) return false;
        if (color == BLACK_COLOR) {
            int edge = index - getRows() * getCols();
            return edge >= 0 && edge < outlineAlive.length && outlineAlive[edge] && outlineExposed(edge, outsideEmpty());
        }
        if (index >= getRows() * getCols()) return false;
        int cols = getCols();
        int row = index / cols, col = index % cols;
        Cell cell = board[row][col];
        if (!cell.alive || cell.color != color) return false;
        boolean[][] outside = outsideEmpty();
        return coloredExposed(row, col, outside);
    }

    boolean collectCell(int slotIndex, int cellIndex) {
        if (phase != Phase.PLAYING || slotIndex < 0 || slotIndex >= slots.length) return false;
        Group group = slots[slotIndex];
        if (group == null || !cellIsExposed(cellIndex, group.color)) return false;
        return removeCell(slotIndex, cellIndex, group);
    }

    // A launched ant already has a verified route. During play the board only
    // loses obstacles, so that route cannot become blocked before arrival.
    boolean collectLaunchedCell(int slotIndex, int cellIndex) {
        if (phase != Phase.PLAYING || board == null || slotIndex < 0 || slotIndex >= slots.length || cellIndex < 0) return false;
        Group group = slots[slotIndex];
        if (group == null) return false;
        int cols = getCols(), tileCount = getRows() * cols;
        if (group.color == BLACK_COLOR) {
            int edge = cellIndex - tileCount;
            if (edge < 0 || edge >= outlineAlive.length || !outlineAlive[edge]) return false;
        } else {
            if (cellIndex >= tileCount) return false;
            Cell cell = board[cellIndex / cols][cellIndex % cols];
            if (!cell.alive || cell.color != group.color) return false;
        }
        return removeCell(slotIndex, cellIndex, group);
    }

    private boolean removeCell(int slotIndex, int cellIndex, Group group) {
        removeBoardTarget(cellIndex);
        group.remaining--;
        if (group.remaining <= 0) slots[slotIndex] = null;
        return true;
    }

    private void removeBoardTarget(int cellIndex) {
        int cols = getCols(), tileCount = getRows() * cols;
        int edge = cellIndex - tileCount;
        if (edge >= 0) {
            outlineAlive[edge] = false;
            outlineRemaining--;
        } else {
            board[cellIndex / cols][cellIndex % cols].alive = false;
            remainingCells--;
        }
        approachTreeValid = false;
        if (outsideDirty || outsideCache == null) return;

        // A removal only adds a passage. Any new reachable cells are reached
        // through the removed tile or across the removed outline segment.
        int tile = edge >= 0 ? edge / 4 : cellIndex;
        int row = tile / cols + 1, col = tile % cols + 1;
        if (edge >= 0) {
            int side = edge % 4;
            int direction = side == 0 ? 0 : side == 1 ? 3 : side == 2 ? 1 : 2;
            int nr = row + OUTSIDE_DR[direction], nc = col + OUTSIDE_DC[direction];
            if (outsideCache[row][col]) floodOutsideFrom(row, col);
            else if (outsideCache[nr][nc]) floodOutsideFrom(nr, nc);
        } else {
            for (int direction = 0; direction < 4; direction++) {
                int nr = row + OUTSIDE_DR[direction], nc = col + OUTSIDE_DC[direction];
                if (outsideCache[nr][nc] && !blockedBetween(row, col, nr, nc, direction)) {
                    floodOutsideFrom(row, col);
                    break;
                }
            }
        }
    }

    void finishFigure() {
        if (phase != Phase.PLAYING || getTotalRemaining() != 0) return;
        cleaned++;
        if (cleaned > best) {
            best = cleaned;
            prefs.edit().putInt("best", best).apply();
        }
        // Prepare and save the next mosaic before displaying the celebration.
        // This also preserves progress if the app closes during the animation.
        level++;
        startFigure();
        save();
        if (cleaned % 10 == 0) {
            String snapshot = prefs.getString(SAVE_KEY, null);
            if (snapshot != null) prefs.edit().putString(CHECKPOINT_KEY, snapshot)
                .putInt("checkpoint_level", cleaned).apply();
        }
        phase = Phase.CELEBRATE;
        celebrationEndsAt = SystemClock.uptimeMillis() + 3600;
    }

    void checkGameOver() {
        if (phase == Phase.PLAYING && getTotalRemaining() > 0 && allSlotsFull() && !anySlotCanMove()) {
            phase = Phase.GAME_OVER;
            prefs.edit().remove(SAVE_KEY).apply();
        }
    }

    boolean allSlotsFull() {
        for (Group group : slots) if (group == null) return false;
        return true;
    }

    private boolean anySlotCanMove() {
        for (Group group : slots) {
            if (group != null && nextExposedCell(group.color, null) >= 0) return true;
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
        queue.clear();
        queue.addAll(buildSafePlan());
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
        outsideDirty = true;
    }

    private List<Group> buildSafePlan() {
        Cell[][] original = copyBoard(board);
        boolean[] originalOutline = outlineAlive.clone();
        int originalRemaining = remainingCells, originalOutlineRemaining = outlineRemaining;
        List<Group> plan = new ArrayList<>();
        while (getTotalRemaining() > 0) {
            boolean[] available = exposedColors();
            List<Integer> choices = new ArrayList<>();
            for (int i = 0; i < available.length; i++) if (available[i]) choices.add(i);
            if (nextExposedCell(BLACK_COLOR, null) >= 0) choices.add(BLACK_COLOR);
            if (choices.isEmpty()) break;
            int color = choices.get(random.nextInt(choices.size()));
            int count = 0;
            int typicalLimit = Math.max(5, 18 - Math.min(13, level));
            int max = color == BLACK_COLOR ? 5 + random.nextInt(10)
                : 1 + random.nextInt(random.nextInt(5) == 0 ? MAX_ANTS_PER_GROUP : typicalLimit);
            while (count < max) {
                int found = nextExposedCell(color, null);
                if (found < 0) break;
                removeBoardTarget(found);
                count++;
            }
            if (count > 0) plan.add(new Group(color, count, count));
        }
        board = original;
        remainingCells = originalRemaining;
        outlineAlive = originalOutline;
        outlineRemaining = originalOutlineRemaining;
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
            if (coloredExposed(r, c, outside)) result[cell.color] = true;
        }
        return result;
    }

    private int findExposed(int color) {
        if (board == null) return -1;
        boolean[][] outside = outsideEmpty();
        for (int r = 0; r < getRows(); r++) for (int c = 0; c < getCols(); c++) {
            Cell cell = board[r][c];
            if (cell.alive && cell.color == color && coloredExposed(r, c, outside)) return r * getCols() + c;
        }
        return -1;
    }

    private boolean[][] outsideEmpty() {
        if (!outsideDirty && outsideCache != null) return outsideCache;
        approachTreeValid = false;
        int h = getRows() + 2, w = getCols() + 2;
        if (outsideCache == null || outsideCache.length != h || outsideCache[0].length != w) {
            outsideCache = new boolean[h][w];
            outsideQueue = new int[h * w];
        } else {
            for (boolean[] row : outsideCache) Arrays.fill(row, false);
        }
        floodOutsideFrom(0, 0);
        outsideDirty = false;
        return outsideCache;
    }

    private void floodOutsideFrom(int row, int col) {
        int h = outsideCache.length, w = outsideCache[0].length;
        int head = 0, tail = 0;
        outsideCache[row][col] = true;
        outsideQueue[tail++] = row * w + col;
        while (head < tail) {
            int pos = outsideQueue[head++], r = pos / w, c = pos % w;
            for (int i = 0; i < 4; i++) {
                int nr = r + OUTSIDE_DR[i], nc = c + OUTSIDE_DC[i];
                if (nr < 0 || nr >= h || nc < 0 || nc >= w || outsideCache[nr][nc]
                        || blockedBetween(r, c, nr, nc, i)) continue;
                boolean empty = nr == 0 || nc == 0 || nr == h - 1 || nc == w - 1 || !board[nr - 1][nc - 1].alive;
                if (empty) {
                    outsideCache[nr][nc] = true;
                    outsideQueue[tail++] = nr * w + nc;
                }
            }
        }
    }

    private void save() {
        if (phase != Phase.PLAYING || board == null) return;
        try {
            // Keep the existing save format while avoiding a JSON object and
            // boxed number for every tile on the UI thread.
            StringBuilder json = new StringBuilder(512 + getRows() * getCols() * 4 + outlineAlive.length + queue.size() * 44);
            json.append("{\"rules_version\":3,\"cleaned\":").append(cleaned)
                .append(",\"level\":").append(level).append(",\"figure\":").append(JSONObject.quote(figureName))
                .append(",\"figure_bag\":[");
            for (int i = 0; i < figureBag.size(); i++) {
                if (i > 0) json.append(',');
                json.append(JSONObject.quote(figureBag.get(i)));
            }
            json.append("],\"board\":[");
            for (int r = 0; r < board.length; r++) {
                if (r > 0) json.append(',');
                json.append('[');
                for (int c = 0; c < board[r].length; c++) {
                    if (c > 0) json.append(',');
                    Cell cell = board[r][c];
                    json.append(cell.alive ? cell.color : -1);
                }
                json.append(']');
            }
            json.append("],\"outline_remaining\":").append(outlineRemaining).append(",\"outline_bits\":\"");
            for (boolean alive : outlineAlive) json.append(alive ? '1' : '0');
            json.append("\",\"queue\":[");
            for (int i = 0; i < queue.size(); i++) {
                if (i > 0) json.append(',');
                appendGroup(json, queue.get(i));
            }
            json.append("],\"options\":");
            appendGroups(json, options);
            json.append(",\"slots\":");
            appendGroups(json, slots);
            json.append('}');
            prefs.edit().putString(SAVE_KEY, json.toString()).apply();
        } catch (Exception ignored) { }
    }

    private void appendGroups(StringBuilder json, Group[] groups) {
        json.append('[');
        for (int i = 0; i < groups.length; i++) {
            if (i > 0) json.append(',');
            appendGroup(json, groups[i]);
        }
        json.append(']');
    }

    private void appendGroup(StringBuilder json, Group group) {
        if (group == null) { json.append("null"); return; }
        json.append("{\"color\":").append(group.color).append(",\"total\":").append(group.total)
            .append(",\"remaining\":").append(group.remaining).append('}');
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
                createOutline();
            }
            if (root.optInt("rules_version", 1) < 3) {
                // Keep the remaining board and rebuild groups in an accessible
                // order under the new outline rules.
                for (int i = 0; i < slots.length; i++) slots[i] = null;
                queue.clear();
                queue.addAll(buildSafePlan());
                for (int i = 0; i < options.length; i++) options[i] = queue.isEmpty() ? null : queue.remove(0);
            }
            return true;
        } catch (Exception error) { return false; }
    }
}
