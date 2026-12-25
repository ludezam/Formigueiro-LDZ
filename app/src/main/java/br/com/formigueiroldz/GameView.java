package br.com.formigueiroldz;

import static br.com.formigueiroldz.GameSceneStyle.CREAM;
import static br.com.formigueiroldz.GameSceneStyle.LIME;
import static br.com.formigueiroldz.GameSceneStyle.MUTED;
import static br.com.formigueiroldz.GameSceneStyle.PETROL;
import static br.com.formigueiroldz.GameSceneStyle.PETROL_DARK;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

final class GameView extends View {
    private static final int INK = 0xFF173A45;
    private static final int SOFT = 0xFF6D7B78;
    private static final int WHITE = 0xFFFFF9EF;
    private static final String[] GROUP_COUNTS = {
        "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14",
        "15", "16", "17", "18", "19", "20", "21", "22", "23", "24", "25", "26", "27", "28", "29", "30"
    };
    private static final String[] OCCUPIED_COUNTS = {"0 / 5", "1 / 5", "2 / 5", "3 / 5", "4 / 5", "5 / 5"};
    private static final int[] CONFETTI_COLORS = {GameEngine.COLORS[0][0], GameEngine.COLORS[1][0], GameEngine.COLORS[2][0], GameEngine.COLORS[3][0], GameEngine.COLORS[4][0], GameEngine.COLORS[5][0]};
    private static final float[] LEG_ANCHORS = {-.13f, .03f, .18f};
    private static final int MAX_ACTIVE_ANTS = 10;
    private static final int BOARD_CHUNK_CELLS = 6;
    private static final int MAX_OUTBOUND_PER_SLOT = 2;
    private static final long ANT_TO_BLOCK_MS = 1200L;
    private static final long ANT_TO_HOME_MS = 1250L;
    private static final long ANT_STAGGER_MS = 120L;
    private static final int ANT_SPRITE_W = 80, ANT_SPRITE_H = 60, ANT_FRAMES = 4;
    private static final int ANT_CREAM_SPRITE = 9;
    private final GameEngine engine;
    private final SoundManager soundManager;
    private final String versionLabel;
    private final GameSceneStyle scene;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Canvas boardCacheCanvas = new Canvas();
    private final Canvas optionsCacheCanvas = new Canvas();
    private final Canvas wellsCacheCanvas = new Canvas();
    private final RectF optionLocal = new RectF();
    private final Rect antSource = new Rect();
    private final Rect badgeSource = new Rect();
    private final RectF antDestination = new RectF();
    private final Paint spritePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path sharedPath = new Path();
    private float[] outlineLines = new float[0];
    private int outlineLineLength;
    private final RectF tileRect = new RectF();
    private final RectF drawRect = new RectF();
    private final RectF boardAreaRect = new RectF();
    private final RectF stageRect = new RectF();
    private final RectF mascotRect = new RectF();
    private final RectF slotsAreaRect = new RectF();
    private final RectF optionsAreaRect = new RectF();
    private final RectF celebrationCard = new RectF();
    private final float[] routePoint = new float[2];
    private final android.graphics.Typeface typefaceNormal = android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.NORMAL);
    private final android.graphics.Typeface typefaceBold = android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean loopRunning;
    private boolean paused;
    private int focusedOption;
    private int homeFocus;
    private int pauseFocus;
    private int gameOverFocus;
    private float width;
    private float height;
    private RectF[] optionRects = new RectF[GameEngine.OPTION_COUNT];
    private RectF playRect = new RectF();
    private RectF continueRect = new RectF();
    private RectF musicRect = new RectF();
    private RectF effectsRect = new RectF();
    private RectF pauseRect = new RectF();
    private RectF resumeRect = new RectF();
    private RectF homeRect = new RectF();
    private RectF[] slotRects = new RectF[GameEngine.SLOT_COUNT];
    private ColumnShift[] columnShifts = new ColumnShift[3];
    private GroupFlight[] groupFlights = new GroupFlight[GameEngine.SLOT_COUNT];
    private long[] nextAntSearchAt = new long[GameEngine.SLOT_COUNT];
    private boolean[] reservedCells;
    private final List<AntRunner> antRunners = new ArrayList<>();
    private final ArrayDeque<int[]> routeBuffers = new ArrayDeque<>();
    private RectF boardBounds = new RectF();
    private float boardLeft, boardTop, boardCell, nestX, nestY;
    private Bitmap[] boardChunks;
    private int chunkColumns;
    private Bitmap optionsCache;
    private Bitmap wellsCache;
    private Bitmap antAtlas;
    private Bitmap badgeAtlas;
    private Bitmap carriedAtlas;
    private int optionsCacheSignature;
    private int wellsCacheSignature = -1;
    private int boardCacheRows = -1, boardCacheCols = -1, boardCacheRevision = -1;
    private float boardCacheCell;
    private int cachedOutlineRemaining = -1;
    private int cachedOutlineRevision = -1;
    private float cachedOutlineLeft, cachedOutlineTop, cachedOutlineCell;
    private long lastTick;
    private long lastRunSaveAt;
    private long antClock, lastAntClockAt;
    private boolean endRush;
    private boolean gameOverCheckNeeded = true;
    private long celebrationStartedAt;
    private GameEngine.Phase lastSeenPhase = GameEngine.Phase.HOME;

    private static final class ColumnShift {
        final GameEngine.Group[] old;
        final GameEngine.Group incoming;
        final long started;
        ColumnShift(GameEngine.Group[] old, GameEngine.Group incoming, long started) {
            this.old = old; this.incoming = incoming; this.started = started;
        }
    }

    private static final class GroupFlight {
        final GameEngine.Group group;
        final float fromX, fromY;
        final long started;
        GroupFlight(GameEngine.Group group, float fromX, float fromY, long started) {
            this.group = group; this.fromX = fromX; this.fromY = fromY; this.started = started;
        }
    }

    private static final class AntRunner {
        static final int TO_BLOCK = 0, TO_HOME = 1;
        int stage = TO_BLOCK;
        int slotIndex;
        int targetCell;
        int color;
        float targetDistance;
        float startX, startY;
        float pathDelta, homeDelta;
        float homeStartDistance;
        int[] approachRoute;
        int approachCount;
        float targetX, targetY;
        long started;
        AntRunner(int slotIndex, int targetCell, int color, float targetDistance, float startX, float startY, long started) {
            this.slotIndex = slotIndex; this.targetCell = targetCell; this.targetDistance = targetDistance;
            this.color = color;
            this.startX = startX; this.startY = startY; this.started = started;
        }
    }

    private final GameFramePacer framePacer = new GameFramePacer();

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            if (!loopRunning) return;
            long now = SystemClock.uptimeMillis();
            boolean wasAnimating = !paused && hasVisualAnimation();
            if (wasAnimating && !framePacer.shouldAdvance(now, isTelevision())) {
                GameView.this.postOnAnimation(this);
                return;
            }
            GameEngine.Phase phaseBefore = engine.getPhase();
            if (!paused) {
                engine.tick();
                advanceAnimations(now);
                if (engine.getPhase() == GameEngine.Phase.GAME_OVER && lastSeenPhase != GameEngine.Phase.GAME_OVER) playSound("lose");
                lastSeenPhase = engine.getPhase();
                lastTick = now;
            } else lastAntClockAt = 0;
            boolean animating = !paused && hasVisualAnimation();
            if (engine.getPhase() != phaseBefore || wasAnimating || animating) invalidate();
            if (animating) GameView.this.postOnAnimation(this);
            else { framePacer.idle(); handler.postDelayed(this, 180L); }
        }
    };

    GameView(Context context, GameEngine engine, SoundManager soundManager) {
        super(context);
        this.engine = engine;
        this.soundManager = soundManager;
        this.versionLabel = readVersionLabel(context);
        this.scene = new GameSceneStyle(getResources());
        setFocusable(true);
        setFocusableInTouchMode(true);
        for (int i = 0; i < optionRects.length; i++) optionRects[i] = new RectF();
        for (int i = 0; i < slotRects.length; i++) slotRects[i] = new RectF();
    }

    private static String readVersionLabel(Context context) {
        try {
            String version = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
            if (version == null || version.isEmpty()) return "";
            int suffix = version.indexOf('-');
            return "v" + (suffix < 0 ? version : version.substring(0, suffix));
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            return "";
        }
    }

    void startLoop() {
        if (!loopRunning) { loopRunning = true; lastAntClockAt = 0; lastTick = SystemClock.uptimeMillis(); handler.post(loop); }
    }

    private boolean hasVisualAnimation() {
        if (engine.getPhase() == GameEngine.Phase.CELEBRATE || !antRunners.isEmpty()) return true;
        for (GroupFlight flight : groupFlights) if (flight != null) return true;
        for (ColumnShift shift : columnShifts) if (shift != null) return true;
        return false;
    }

    private boolean isTelevision() {
        return isTv() || (getResources().getConfiguration().uiMode
            & android.content.res.Configuration.UI_MODE_TYPE_MASK)
            == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION;
    }

    void stopLoop() { loopRunning = false; handler.removeCallbacks(loop); }

    boolean handleBack() {
        if (engine.getPhase() == GameEngine.Phase.PLAYING) { paused = !paused; invalidate(); return true; }
        if (paused) { paused = false; invalidate(); return true; }
        return false;
    }

    boolean handleKey(int keyCode) {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK) return handleBack();
        if (paused) {
            if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP || keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) pauseFocus = 1 - pauseFocus;
            else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || keyCode == android.view.KeyEvent.KEYCODE_ENTER) {
                if (pauseFocus == 0) paused = false;
                else { engine.saveCurrentRun(); engine.showHome(); paused = false; }
            } else return false;
            invalidate(); return true;
        }
        if (engine.getPhase() == GameEngine.Phase.HOME) {
            int itemCount = engine.hasSavedRun() ? 4 : 3;
            if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) homeFocus = (homeFocus + 1) % itemCount;
            else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP) homeFocus = (homeFocus + itemCount - 1) % itemCount;
            else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || keyCode == android.view.KeyEvent.KEYCODE_ENTER) {
                if (homeFocus == 0) startNewRun();
                else if (engine.hasSavedRun() && homeFocus == 1) { clearVisuals(); engine.resumeRun(); }
                else if (homeFocus == (engine.hasSavedRun() ? 2 : 1)) soundManager.toggleMusic();
                else soundManager.toggleEffects();
            } else return false;
            invalidate();
            return true;
        }
        if (engine.getPhase() == GameEngine.Phase.GAME_OVER) {
            if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP || keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
                gameOverFocus = 1 - gameOverFocus;
            } else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || keyCode == android.view.KeyEvent.KEYCODE_ENTER) {
                if (gameOverFocus == 0) retryFromGameOver();
                else {
                    engine.showHome();
                    clearVisuals();
                    homeFocus = 0;
                }
            } else {
                return false;
            }
            invalidate();
            return true;
        }
        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT) moveOptionFocus(-1);
        else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) moveOptionFocus(1);
        else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP || keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) { /* only the top row is selectable */ }
        else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || keyCode == android.view.KeyEvent.KEYCODE_ENTER) {
            chooseTopOption(focusedOption);
        } else return false;
        invalidate();
        return true;
    }

    private void startNewRun() {
        clearVisuals();
        engine.newRun();
        focusedOption = 0;
        gameOverFocus = 0;
        lastSeenPhase = engine.getPhase();
    }

    private void retryFromGameOver() {
        if (!engine.hasCheckpoint()) { startNewRun(); return; }
        clearVisuals();
        engine.resumeCheckpoint();
        gameOverFocus = 0;
        lastSeenPhase = engine.getPhase();
    }

    private boolean optionAvailable(int index) {
        GameEngine.Group group = engine.getOption(index);
        return index >= 0 && index < 3 && group != null;
    }

    private void moveOptionFocus(int direction) {
        for (int i = focusedOption + direction; i >= 0 && i < 3; i += direction) {
            if (optionAvailable(i)) { focusedOption = i; return; }
        }
    }

    private void clearVisuals() {
        endRush = false;
        for (AntRunner runner : antRunners) releaseRoute(runner.approachRoute);
        antRunners.clear();
        gameOverCheckNeeded = true;
        for (int i = 0; i < groupFlights.length; i++) groupFlights[i] = null;
        for (int i = 0; i < nextAntSearchAt.length; i++) nextAntSearchAt[i] = 0L;
        reservedCells = null;
        for (int i = 0; i < columnShifts.length; i++) columnShifts[i] = null;
    }

    private void chooseTopOption(int index) {
        if (index < 0 || index > 2 || columnShifts[index] != null) return;
        int freeSlot = -1;
        for (int i = 0; i < GameEngine.SLOT_COUNT; i++) {
            if (engine.getSlot(i) == null && groupFlights[i] == null) { freeSlot = i; break; }
        }
        GameEngine.Group selected = engine.getOption(index);
        if (freeSlot < 0 || selected == null) return;
        updateAntClock(SystemClock.uptimeMillis());
        GameEngine.Group[] old = {engine.getOption(index), engine.getOption(index + 3), engine.getOption(index + 6)};
        float fromX = optionRects[index].centerX(), fromY = optionRects[index].centerY();
        if (!engine.chooseOption(index)) return;
        gameOverCheckNeeded = true;
        long now = SystemClock.uptimeMillis();
        columnShifts[index] = new ColumnShift(old, engine.getOption(index + 6), now);
        groupFlights[freeSlot] = new GroupFlight(selected, fromX, fromY, now);
        if (!optionAvailable(focusedOption)) {
            for (int i = 0; i < 3; i++) if (optionAvailable(i)) { focusedOption = i; break; }
        }
        playSound("step");
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        long drawStarted = System.nanoTime();
        super.onDraw(canvas);
        width = canvas.getWidth(); height = canvas.getHeight();
        canvas.drawColor(PETROL);
        if (engine.getPhase() == GameEngine.Phase.HOME) drawHome(canvas);
        else if (engine.getPhase() == GameEngine.Phase.GAME_OVER) drawGameOver(canvas);
        else drawGame(canvas);
        if (paused) drawPause(canvas);
        if (loopRunning && !paused && hasVisualAnimation()) {
            framePacer.drawn(SystemClock.uptimeMillis(), (System.nanoTime() - drawStarted) / 1_000_000f, isTelevision());
        }
    }

    private boolean isTv() { return width > height; }

    private void drawHome(Canvas canvas) {
        boolean tv = isTv();
        boolean saved = engine.hasSavedRun();
        float min = Math.min(width, height);
        float textX = tv ? width * .075f : width * .5f;
        float centerX = tv ? width * .238f : width * .5f;
        float buttonW = width * (tv ? .326f : .76f);
        float buttonH = height * (tv ? .089f : .065f);
        float gap = height * .016f;
        float y = height * (tv ? .376f : .52f);
        Paint.Align alignment = tv ? Paint.Align.LEFT : Paint.Align.CENTER;
        text(canvas, "Formigueiro LDZ", textX, height * (tv ? .248f : .112f),
            Math.min(min * .078f, width * (tv ? .043f : .094f)), CREAM, true, alignment);
        text(canvas, "Um mosaico de cada vez", textX, height * (tv ? .308f : .16f),
            min * (tv ? .034f : .043f), MUTED, false, alignment);

        float artW = Math.min(width * (tv ? .47f : .88f), height * (tv ? 1.15f : .30f) * 16f / 9f);
        float artH = artW * 9f / 16f;
        float artX = width * (tv ? .704f : .50f);
        float artY = tv ? (height - artH) * .5f : height * .204f;
        mascotRect.set(artX - artW * .5f, artY, artX + artW * .5f, artY + artH);
        scene.mascot(canvas, mascotRect);

        float half = buttonW * .5f;
        playRect.set(centerX - half, y, centerX + half, y + buttonH);
        drawButton(canvas, playRect, saved ? "Nova sequência" : "Jogar", LIME, true, homeFocus == 0 && tv);
        y += buttonH + gap;
        if (saved) {
            continueRect.set(centerX - half, y, centerX + half, y + buttonH);
            drawButton(canvas, continueRect, engine.hasCurrentRun() ? "Continuar partida" : "Voltar ao marco " + engine.getCheckpoint(), GameEngine.COLORS[1][0],
                false, homeFocus == 1 && tv);
            y += buttonH + gap;
        }
        float toggleH = height * (tv ? .061f : .054f);
        float halfToggle = tv ? half : half * .94f;
        musicRect.set(centerX - halfToggle, y, centerX + halfToggle, y + toggleH);
        effectsRect.set(centerX - halfToggle, y + toggleH + gap, centerX + halfToggle, y + 2f * toggleH + gap);
        int musicIndex = saved ? 2 : 1;
        drawButton(canvas, musicRect, soundManager.isMusicEnabled() ? "Música ligada" : "Música desligada",
            GameEngine.COLORS[1][0], false, homeFocus == musicIndex && tv);
        drawButton(canvas, effectsRect, soundManager.isEffectsEnabled() ? "Efeitos ligados" : "Efeitos desligados",
            LIME, false, homeFocus == musicIndex + 1 && tv);
        text(canvas, "Recorde: " + engine.getBest() + " mosaicos", textX, height * (tv ? .855f : .887f),
            min * (tv ? .032f : .044f), CREAM, true, alignment);
        text(canvas, "Cor e símbolo sempre combinam", textX, height * (tv ? .906f : .938f),
            min * (tv ? .026f : .036f), MUTED, false, alignment);
        if (!versionLabel.isEmpty()) {
            text(canvas, versionLabel, width * .965f, height * .974f,
                min * (tv ? .022f : .028f), MUTED, false, Paint.Align.RIGHT);
        }
    }

    private void drawGame(Canvas canvas) {
        if (engine.getPhase() == GameEngine.Phase.CELEBRATE) {
            drawCelebration(canvas);
            return;
        }
        boolean tv = isTv();
        float min = Math.min(width, height);
        text(canvas, engine.getFigureName(), tv ? width * .047f : width * .5f, height * .080f,
            min * (tv ? .062f : .071f), CREAM, true, tv ? Paint.Align.LEFT : Paint.Align.CENTER);
        text(canvas, "Mosaico " + (engine.getCleaned() + 1), tv ? width * .047f : width * .5f, height * .116f,
            min * (tv ? .029f : .040f), MUTED, false, tv ? Paint.Align.LEFT : Paint.Align.CENTER);
        if (tv) {
            text(canvas, "Voltar   Pausar", width * .948f, height * .090f, min * .028f, MUTED, false, Paint.Align.RIGHT);
        } else {
            float pauseSize = Math.max(min * .103f, 48f * getResources().getDisplayMetrics().density);
            pauseRect.set(width - pauseSize * 1.31f, height * .037f, width - pauseSize * .31f,
                height * .037f + pauseSize);
            drawButton(canvas, pauseRect, "Ⅱ", GameEngine.COLORS[1][0], false);
        }
        RectF boardArea = boardAreaRect;
        RectF slotsArea = slotsAreaRect;
        RectF optionsArea = optionsAreaRect;
        if (tv) {
            stageRect.set(width * .042f, height * .155f, width * .604f, height * .923f);
            boardArea.set(width * .064f, height * .189f, width * .564f, height * .869f);
            slotsArea.set(width * .633f, height * .211f, width * .948f, height * .320f);
            optionsArea.set(width * .633f, height * .424f, width * .948f, height * .866f);
        } else {
            stageRect.set(width * .047f, height * .144f, width * .953f, height * .575f);
            boardArea.set(width * .079f, height * .163f, width * .921f, height * .524f);
            slotsArea.set(width * .054f, height * .641f, width * .946f, height * .709f);
            optionsArea.set(width * .054f, height * .765f, width * .946f, height * .972f);
        }
        scene.mosaicStage(canvas, stageRect, min * .027f);
        float labelSize = min * (tv ? .031f : .043f);
        text(canvas, (endRush || engine.allSlotsFull()) ? "Formigas em campo · 2×" : "Formigas em campo", slotsArea.left, slotsArea.top - min * .019f,
            labelSize, CREAM, true, Paint.Align.LEFT);
        text(canvas, OCCUPIED_COUNTS[activeGroupCount()], slotsArea.right,
            slotsArea.top - min * .019f, labelSize, MUTED, false, Paint.Align.RIGHT);
        text(canvas, "Escolha na primeira linha", optionsArea.left, optionsArea.top - min * .019f,
            labelSize, CREAM, true, Paint.Align.LEFT);
        if (tv) {
            text(canvas, "←  →   Escolher      OK   Enviar", optionsArea.left, height * .925f,
                min * .027f, MUTED, false, Paint.Align.LEFT);
        }
        drawBoard(canvas, boardArea);
        drawSlots(canvas, slotsArea);
        drawOptions(canvas, optionsArea);
        drawGroupFlights(canvas);
    }

    private void drawBoard(Canvas canvas, RectF area) {
        int rows = Math.max(1, engine.getRows()), cols = Math.max(1, engine.getCols());
        float cell = Math.min(area.width() / cols, area.height() / rows);
        float left = area.centerX() - cell * cols * .5f;
        float top = area.centerY() - cell * rows * .5f;
        boardLeft = left; boardTop = top; boardCell = cell;
        boardBounds.set(left - cell * .2f, top - cell * .2f, left + cell * cols + cell * .2f, top + cell * rows + cell * .2f);
        nestX = isTv() ? Math.min(width * .605f, boardBounds.right + cell * .58f) : boardBounds.centerX();
        nestY = isTv() ? Math.min(height - cell * .27f, boardBounds.bottom + cell * .42f)
            : Math.min(height * .561f, boardBounds.bottom + cell * .42f);
        drawCachedTiles(canvas, rows, cols, cell);
        drawOutline(canvas, rows, cols, cell);
        drawNest(canvas, cell);
        drawMovingAnts(canvas, boardBounds, cell);
    }

    private void drawOutline(Canvas canvas, int rows, int cols, float cell) {
        int remaining = engine.getOutlineRemaining();
        if (remaining != cachedOutlineRemaining || cachedOutlineRevision != engine.getBoardRevision()
                || boardLeft != cachedOutlineLeft || boardTop != cachedOutlineTop || cell != cachedOutlineCell) {
            int count = engine.getOutlineSegmentCount();
            if (outlineLines.length < count * 4) outlineLines = new float[count * 4];
            outlineLineLength = 0;
            for (int segment = 0; segment < count; segment++) {
                if (!engine.isOutlineSegmentAlive(segment)) continue;
                int cellIndex = segment / 4, side = segment % 4;
                int row = cellIndex / cols, col = cellIndex % cols;
                float left = boardLeft + col * cell, top = boardTop + row * cell;
                int i = outlineLineLength;
                if (side == 0) { outlineLines[i] = left; outlineLines[i + 1] = top; outlineLines[i + 2] = left + cell; outlineLines[i + 3] = top; }
                else if (side == 1) { outlineLines[i] = left + cell; outlineLines[i + 1] = top; outlineLines[i + 2] = left + cell; outlineLines[i + 3] = top + cell; }
                else if (side == 2) { outlineLines[i] = left + cell; outlineLines[i + 1] = top + cell; outlineLines[i + 2] = left; outlineLines[i + 3] = top + cell; }
                else { outlineLines[i] = left; outlineLines[i + 1] = top + cell; outlineLines[i + 2] = left; outlineLines[i + 3] = top; }
                outlineLineLength += 4;
            }
            cachedOutlineRemaining = remaining;
            cachedOutlineRevision = engine.getBoardRevision();
            cachedOutlineLeft = boardLeft; cachedOutlineTop = boardTop; cachedOutlineCell = cell;
        }
        if (remaining <= 0) return;
        paint.setColor(0xFF111719); paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.SQUARE); paint.setStrokeWidth(Math.max(1.5f, cell * .045f));
        canvas.drawLines(outlineLines, 0, outlineLineLength, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawCachedTiles(Canvas canvas, int rows, int cols, float cell) {
        boolean resize = boardChunks == null || rows != boardCacheRows || cols != boardCacheCols
            || Math.abs(cell - boardCacheCell) > .01f;
        if (resize) {
            chunkColumns = (cols + BOARD_CHUNK_CELLS - 1) / BOARD_CHUNK_CELLS;
            int chunkRows = (rows + BOARD_CHUNK_CELLS - 1) / BOARD_CHUNK_CELLS;
            boardChunks = new Bitmap[chunkRows * chunkColumns];
            for (int cr = 0; cr < chunkRows; cr++) for (int cc = 0; cc < chunkColumns; cc++) {
                int nr = Math.min(BOARD_CHUNK_CELLS, rows - cr * BOARD_CHUNK_CELLS);
                int nc = Math.min(BOARD_CHUNK_CELLS, cols - cc * BOARD_CHUNK_CELLS);
                boardChunks[cr * chunkColumns + cc] = Bitmap.createBitmap(
                    Math.max(1, Math.round(nc * cell)), Math.max(1, Math.round(nr * cell)), Bitmap.Config.ARGB_8888);
            }
        }
        if (resize || engine.getBoardRevision() != boardCacheRevision) {
            float inset = Math.max(1f, cell * .035f);
            for (int i = 0; i < boardChunks.length; i++) {
                Bitmap chunk = boardChunks[i];
                chunk.eraseColor(android.graphics.Color.TRANSPARENT);
                boardCacheCanvas.setBitmap(chunk);
                int firstRow = (i / chunkColumns) * BOARD_CHUNK_CELLS;
                int firstCol = (i % chunkColumns) * BOARD_CHUNK_CELLS;
                for (int r = firstRow; r < Math.min(rows, firstRow + BOARD_CHUNK_CELLS); r++)
                    for (int c = firstCol; c < Math.min(cols, firstCol + BOARD_CHUNK_CELLS); c++) {
                        if (!engine.isCellAlive(r, c)) continue;
                        int colorIndex = engine.getCellColor(r, c);
                        float x = (c - firstCol) * cell, y = (r - firstRow) * cell;
                        tileRect.set(x + inset, y + inset, x + cell - inset, y + cell - inset);
                        paint.setColor(GameEngine.COLORS[colorIndex][0]); paint.setStyle(Paint.Style.FILL);
                        boardCacheCanvas.drawRoundRect(tileRect, cell * .11f, cell * .11f, paint);
                        paint.setColor(0x55304445); paint.setStyle(Paint.Style.STROKE);
                        paint.setStrokeWidth(Math.max(1f, cell * .018f));
                        boardCacheCanvas.drawRoundRect(tileRect, cell * .11f, cell * .11f, paint);
                        drawSymbol(boardCacheCanvas, tileRect.centerX(), tileRect.centerY(), cell * .26f, colorIndex, 0xDFFFFFFF);
                    }
            }
            boardCacheRows = rows; boardCacheCols = cols;
            boardCacheRevision = engine.getBoardRevision();
            boardCacheCell = cell;
        }
        for (int i = 0; i < boardChunks.length; i++) {
            int firstRow = (i / chunkColumns) * BOARD_CHUNK_CELLS;
            int firstCol = (i % chunkColumns) * BOARD_CHUNK_CELLS;
            int nr = Math.min(BOARD_CHUNK_CELLS, rows - firstRow);
            int nc = Math.min(BOARD_CHUNK_CELLS, cols - firstCol);
            drawRect.set(boardLeft + firstCol * cell, boardTop + firstRow * cell,
                boardLeft + (firstCol + nc) * cell, boardTop + (firstRow + nr) * cell);
            canvas.drawBitmap(boardChunks[i], null, drawRect, null);
        }
    }

    private void clearCachedCell(int cellIndex) {
        if (boardChunks == null || boardCacheRevision != engine.getBoardRevision() || cellIndex < 0) return;
        int cols = engine.getCols(), row = cellIndex / cols, col = cellIndex % cols;
        int chunk = (row / BOARD_CHUNK_CELLS) * chunkColumns + col / BOARD_CHUNK_CELLS;
        if (chunk >= boardChunks.length) return;
        boardCacheCanvas.setBitmap(boardChunks[chunk]);
        float x = (col % BOARD_CHUNK_CELLS) * boardCacheCell;
        float y = (row % BOARD_CHUNK_CELLS) * boardCacheCell;
        tileRect.set(x, y, x + boardCacheCell, y + boardCacheCell);
        boardCacheCanvas.save();
        boardCacheCanvas.clipRect(tileRect);
        boardCacheCanvas.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR);
        boardCacheCanvas.restore();
    }

    private void updateAntClock(long now) {
        if (engine.getPhase() != GameEngine.Phase.PLAYING) endRush = false;
        else if (engine.allGroupsPlaced()) endRush = true;
        if (lastAntClockAt != 0) {
            long delta = Math.max(0L, now - lastAntClockAt);
            antClock += delta * (endRush || engine.allSlotsFull() ? 2L : 1L);
        }
        lastAntClockAt = now;
    }

    private void advanceAnimations(long now) {
        updateAntClock(now);
        boolean saveNeeded = false;
        for (int i = 0; i < columnShifts.length; i++) {
            if (columnShifts[i] != null && now - columnShifts[i].started >= 260) columnShifts[i] = null;
        }
        for (int i = 0; i < groupFlights.length; i++) {
            if (groupFlights[i] != null && now - groupFlights[i].started >= 360) groupFlights[i] = null;
        }
        if (engine.getPhase() != GameEngine.Phase.PLAYING || boardCell <= 0f) return;

        for (int i = antRunners.size() - 1; i >= 0; i--) {
            AntRunner runner = antRunners.get(i);
            long elapsed = antClock - runner.started;
            if (runner.stage == AntRunner.TO_BLOCK && elapsed >= ANT_TO_BLOCK_MS) {
                GameEngine.Group group = engine.getSlot(runner.slotIndex);
                if (group != null && engine.collectLaunchedCell(runner.slotIndex, runner.targetCell)) {
                    if (runner.color != GameEngine.BLACK_COLOR) clearCachedCell(runner.targetCell);
                    saveNeeded = true;
                    if (engine.getSlot(runner.slotIndex) == null) playSound("group");
                    playSound("block");
                    runner.stage = AntRunner.TO_HOME;
                    runner.homeStartDistance = runner.targetDistance;
                    float homeDistance = boardBounds.width() + boardBounds.height();
                    runner.homeDelta = shortestPerimeterDelta(runner.homeStartDistance, homeDistance, perimeterLength());
                    runner.slotIndex = -1;
                    runner.started = antClock;
                } else { releaseRoute(runner.approachRoute); antRunners.remove(i); }
            } else if (runner.stage == AntRunner.TO_HOME && elapsed >= ANT_TO_HOME_MS) {
                releaseRoute(runner.approachRoute);
                antRunners.remove(i);
                playSound("step");
            }
        }

        int cellCount = engine.getRows() * engine.getCols();
        boolean reservationsReady = false;
        float startDistance = boardBounds.width();
        for (int slot = 0; slot < GameEngine.SLOT_COUNT; slot++) {
            GameEngine.Group group = engine.getSlot(slot);
            if (group == null || groupFlights[slot] != null || antClock < nextAntSearchAt[slot]) continue;
            nextAntSearchAt[slot] = antClock + 160L;
            if (!reservationsReady) {
                int targetCount = cellCount * 5;
                if (reservedCells == null || reservedCells.length != targetCount) reservedCells = new boolean[targetCount];
                else Arrays.fill(reservedCells, false);
                for (AntRunner runner : antRunners) if (runner.stage == AntRunner.TO_BLOCK && runner.targetCell >= 0) reservedCells[runner.targetCell] = true;
                reservationsReady = true;
            }
            int launched = countOutboundAnts(slot);
            int waveLimit = Math.min(MAX_OUTBOUND_PER_SLOT, group.remaining);
            while (launched < waveLimit && antRunners.size() < MAX_ACTIVE_ANTS) {
                int target = findAvailableCell(group.color, reservedCells);
                if (target < 0) break;
                int[] route = acquireRoute((engine.getRows() + 2) * (engine.getCols() + 2));
                int routeCount = engine.fillApproachRoute(target, route);
                if (routeCount == 0) { releaseRoute(route); break; }
                float targetDistance = outsideNodePerimeterDistance(route[0]);
                AntRunner runner = new AntRunner(slot, target, group.color, targetDistance,
                    slotRects[slot].centerX(), slotRects[slot].centerY(), antClock + slot * 40L + launched * ANT_STAGGER_MS);
                runner.approachRoute = route;
                runner.approachCount = routeCount;
                pointOnApproachRoute(runner, 1f, routePoint);
                runner.targetX = routePoint[0]; runner.targetY = routePoint[1];
                if (group.color == GameEngine.BLACK_COLOR) outlineSegmentPoint(target - cellCount, runner);
                runner.pathDelta = shortestPerimeterDelta(startDistance, targetDistance, perimeterLength());
                antRunners.add(runner);
                reservedCells[target] = true;
                launched++;
                playSound("step");
            }
        }

        if (saveNeeded && now - lastRunSaveAt >= 500L) {
            engine.saveCurrentRun();
            lastRunSaveAt = now;
        }
        if (saveNeeded || gameOverCheckNeeded) {
            engine.checkGameOver();
            gameOverCheckNeeded = false;
        }
        if (engine.getTotalRemaining() == 0 && antRunners.isEmpty() && noFlights()) {
            engine.finishFigure();
            if (engine.getPhase() == GameEngine.Phase.CELEBRATE) {
                celebrationStartedAt = now;
                playSound("win");
            }
        }
    }

    private int[] acquireRoute(int length) {
        while (!routeBuffers.isEmpty()) {
            int[] route = routeBuffers.removeLast();
            if (route.length == length) return route;
        }
        return new int[length];
    }

    private void releaseRoute(int[] route) {
        if (route != null && routeBuffers.size() < MAX_ACTIVE_ANTS) routeBuffers.addLast(route);
    }

    private int countOutboundAnts(int slot) {
        int count = 0;
        for (AntRunner runner : antRunners) if (runner.stage == AntRunner.TO_BLOCK && runner.slotIndex == slot) count++;
        return count;
    }

    private int findAvailableCell(int color, boolean[] reserved) {
        return engine.nextExposedCell(color, reserved);
    }

    private float perimeterLength() { return 2f * (boardBounds.width() + boardBounds.height()); }

    private float shortestPerimeterDelta(float from, float to, float length) {
        float clockwise = (to - from) % length;
        if (clockwise < 0f) clockwise += length;
        return clockwise <= length * .5f ? clockwise : clockwise - length;
    }

    private float outsideNodePerimeterDistance(int node) {
        int w = engine.getCols() + 2, row = node / w, col = node % w;
        float x = boardLeft + (col - .5f) * boardCell;
        float y = boardTop + (row - .5f) * boardCell;
        if (row == 0) return Math.max(0f, Math.min(boardBounds.width(), x - boardBounds.left));
        if (col == w - 1) return boardBounds.width() + Math.max(0f, Math.min(boardBounds.height(), y - boardBounds.top));
        if (row == engine.getRows() + 1) return boardBounds.width() + boardBounds.height()
            + Math.max(0f, Math.min(boardBounds.width(), boardBounds.right - x));
        return 2f * boardBounds.width() + boardBounds.height()
            + Math.max(0f, Math.min(boardBounds.height(), boardBounds.bottom - y));
    }

    private void pointOnPerimeter(float distance, float[] out) {
        float w = boardBounds.width(), h = boardBounds.height(), length = perimeterLength();
        distance = ((distance % length) + length) % length;
        if (distance <= w) { out[0] = boardBounds.left + distance; out[1] = boardBounds.top; return; }
        distance -= w;
        if (distance <= h) { out[0] = boardBounds.right; out[1] = boardBounds.top + distance; return; }
        distance -= h;
        if (distance <= w) { out[0] = boardBounds.right - distance; out[1] = boardBounds.bottom; return; }
        distance -= w;
        out[0] = boardBounds.left; out[1] = boardBounds.bottom - distance;
    }

    private void pointOnApproachRoute(AntRunner runner, float progress, float[] out) {
        if (runner.approachCount <= 1) {
            outsideNodePoint(runner.approachRoute[0], out);
            return;
        }
        float position = Math.max(0f, Math.min(1f, progress)) * (runner.approachCount - 1);
        int step = Math.min(runner.approachCount - 2, (int) position);
        float fraction = position - step;
        outsideNodePoint(runner.approachRoute[step], out);
        float x1 = routePoint[0], y1 = routePoint[1];
        outsideNodePoint(runner.approachRoute[step + 1], routePoint);
        out[0] = x1 + (routePoint[0] - x1) * fraction;
        out[1] = y1 + (routePoint[1] - y1) * fraction;
    }

    private void outlineSegmentPoint(int segment, AntRunner runner) {
        int cols = engine.getCols(), cellIndex = segment / 4, side = segment % 4;
        int row = cellIndex / cols, col = cellIndex % cols;
        float left = boardLeft + col * boardCell, top = boardTop + row * boardCell;
        if (side == 0) { runner.targetX = left + boardCell * .5f; runner.targetY = top; }
        else if (side == 1) { runner.targetX = left + boardCell; runner.targetY = top + boardCell * .5f; }
        else if (side == 2) { runner.targetX = left + boardCell * .5f; runner.targetY = top + boardCell; }
        else { runner.targetX = left; runner.targetY = top + boardCell * .5f; }
    }

    private void outsideNodePoint(int node, float[] out) {
        int w = engine.getCols() + 2;
        out[0] = boardLeft + (node % w - .5f) * boardCell;
        out[1] = boardTop + (node / w - .5f) * boardCell;
    }

    private void drawMovingAnts(Canvas canvas, RectF perimeter, float cell) {
        long now = SystemClock.uptimeMillis();
        for (AntRunner runner : antRunners) {
            float x, y;
            if (runner.stage == AntRunner.TO_BLOCK) {
                float p = Math.max(0f, Math.min(1f, (antClock - runner.started) / (float) ANT_TO_BLOCK_MS));
                if (p < .18f) {
                    float t = p / .18f;
                    if (t < .5f) {
                        x = runner.startX + (perimeter.right - runner.startX) * (t * 2f);
                        y = runner.startY;
                    } else {
                        x = perimeter.right;
                        y = runner.startY + (perimeter.top - runner.startY) * ((t - .5f) * 2f);
                    }
                } else if (p < .72f) {
                    pointOnPerimeter(boardBounds.width() + runner.pathDelta * ((p - .18f) / .54f), routePoint);
                    x = routePoint[0]; y = routePoint[1];
                } else if (p < .90f) {
                    pointOnApproachRoute(runner, (p - .72f) / .18f, routePoint);
                    x = routePoint[0]; y = routePoint[1];
                } else {
                    pointOnApproachRoute(runner, 1f, routePoint);
                    float t = (p - .90f) / .10f;
                    x = routePoint[0] + (runner.targetX - routePoint[0]) * t;
                    y = routePoint[1] + (runner.targetY - routePoint[1]) * t;
                }
            } else {
                float p = Math.max(0f, Math.min(1f, (antClock - runner.started) / (float) ANT_TO_HOME_MS));
                if (p < .10f) {
                    pointOnApproachRoute(runner, 1f, routePoint);
                    float t = p / .10f;
                    x = runner.targetX + (routePoint[0] - runner.targetX) * t;
                    y = runner.targetY + (routePoint[1] - runner.targetY) * t;
                } else if (p < .35f) {
                    pointOnApproachRoute(runner, 1f - (p - .10f) / .25f, routePoint);
                    x = routePoint[0]; y = routePoint[1];
                } else {
                    pointOnPerimeter(runner.homeStartDistance + runner.homeDelta * ((p - .35f) / .65f), routePoint);
                    x = routePoint[0]; y = routePoint[1];
                }
                if (p > .88f) {
                    float t = (p - .88f) / .12f;
                    if (t < .5f) y += (nestY - y) * (t * 2f);
                    else { y = nestY; x += (nestX - x) * ((t - .5f) * 2f); }
                }
            }
            float antSize = Math.max(18f, cell * .48f);
            if (runner.stage == AntRunner.TO_HOME && (antClock - runner.started) / (float) ANT_TO_HOME_MS > .88f) {
                float shrink = Math.min(.78f, ((antClock - runner.started) / (float) ANT_TO_HOME_MS - .88f) / .12f * .78f);
                antSize *= 1f - shrink;
            }
            int frame = (int) ((antClock % 150L) * ANT_FRAMES / 150L + runner.targetCell) % ANT_FRAMES;
            drawAntSprite(canvas, x, y, antSize, runner.color, frame);
            if (runner.stage == AntRunner.TO_HOME) drawCarriedBlock(canvas, x + cell * .28f, y - cell * .15f, cell * .29f, runner.color);
        }
    }

    private void drawCarriedBlock(Canvas canvas, float x, float y, float size, int colorIndex) {
        if (carriedAtlas == null) {
            carriedAtlas = Bitmap.createBitmap(64 * GameEngine.COLORS.length, 64, Bitmap.Config.ARGB_8888);
            Canvas atlas = new Canvas(carriedAtlas);
            for (int color = 0; color < GameEngine.COLORS.length; color++) {
                float cx = color * 64 + 32f;
                drawRect.set(cx - 27f, 5f, cx + 27f, 59f);
                paint.setColor(GameEngine.COLORS[color][0]); paint.setStyle(Paint.Style.FILL);
                atlas.drawRoundRect(drawRect, 7f, 7f, paint);
                if (color != GameEngine.BLACK_COLOR) {
                    paint.setColor(INK); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(3.8f);
                    atlas.drawRoundRect(drawRect, 7f, 7f, paint);
                    drawSymbol(atlas, cx, 32f, 14.6f, color, WHITE);
                }
            }
        }
        badgeSource.set(colorIndex * 64, 0, (colorIndex + 1) * 64, 64);
        float half = size * (32f / 54f);
        drawRect.set(x - half, y - half, x + half, y + half);
        canvas.drawBitmap(carriedAtlas, badgeSource, drawRect, spritePaint);
    }

    private void drawNest(Canvas canvas, float cell) {
        float moundW = Math.max(30f, cell * .92f), moundH = Math.max(18f, cell * .46f);
        Path mound = sharedPath;
        mound.reset();
        mound.moveTo(nestX - moundW * .52f, nestY + moundH * .30f);
        mound.quadTo(nestX - moundW * .34f, nestY - moundH * .80f, nestX, nestY - moundH * .25f);
        mound.quadTo(nestX + moundW * .40f, nestY - moundH * .88f, nestX + moundW * .52f, nestY + moundH * .30f);
        mound.close();
        paint.setColor(0xFFB87743); paint.setStyle(Paint.Style.FILL); canvas.drawPath(mound, paint);
        paint.setColor(0xFF70432F); canvas.drawOval(nestX - moundW * .22f, nestY - moundH * .06f, nestX + moundW * .22f, nestY + moundH * .38f, paint);
        paint.setColor(0xFF658344); paint.setStrokeWidth(Math.max(2f, cell * .045f)); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(nestX - moundW * .32f, nestY - moundH * .20f, nestX - moundW * .40f, nestY - moundH * .55f, paint);
        canvas.drawLine(nestX + moundW * .28f, nestY - moundH * .18f, nestX + moundW * .38f, nestY - moundH * .50f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private boolean noFlights() {
        for (GroupFlight flight : groupFlights) if (flight != null) return false;
        return true;
    }

    private void drawSlots(Canvas canvas, RectF area) {
        float gap = area.width() * .018f;
        float slotW = (area.width() - gap * 4f) / 5f;
        for (int i = 0; i < GameEngine.SLOT_COUNT; i++) {
            float left = area.left + i * (slotW + gap);
            RectF box = slotRects[i];
            box.set(left, area.top, left + slotW, area.bottom);
            GameEngine.Group group = engine.getSlot(i);
            scene.dock(canvas, box, group != null && groupFlights[i] == null);
            if (group != null && groupFlights[i] == null) {
                drawGroupBadge(canvas, box.centerX(), box.centerY(), Math.min(box.width(), box.height()) * .41f, group);
            }
        }
    }

    private void drawGroupFlights(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        for (int i = 0; i < groupFlights.length; i++) {
            GroupFlight flight = groupFlights[i];
            if (flight == null) continue;
            float t = Math.min(1f, Math.max(0f, (now - flight.started) / 360f));
            float eased = 1f - (1f - t) * (1f - t);
            RectF target = slotRects[i];
            float x = flight.fromX + (target.centerX() - flight.fromX) * eased;
            float y = flight.fromY + (target.centerY() - flight.fromY) * eased - (float) Math.sin(Math.PI * t) * Math.min(height * .08f, 62f);
            drawGroupBadge(canvas, x, y, Math.min(target.width(), target.height()) * .34f, flight.group);
        }
    }

    private void drawGroupBadge(Canvas canvas, float cx, float cy, float radius, GameEngine.Group group) {
        if (badgeAtlas == null) {
            badgeAtlas = Bitmap.createBitmap(96 * GameEngine.COLORS.length, 96, Bitmap.Config.ARGB_8888);
            Canvas atlas = new Canvas(badgeAtlas);
            for (int color = 0; color < GameEngine.COLORS.length; color++) {
                float x = color * 96 + 48f;
                if (color != GameEngine.BLACK_COLOR) {
                    drawSymbol(atlas, x, 48f + 36f * .075f, 36f, color, GameEngine.COLORS[color][1]);
                }
                drawSymbol(atlas, x, 48f, 36f, color, GameEngine.COLORS[color][0]);
            }
        }
        badgeSource.set(group.color * 96, 0, (group.color + 1) * 96, 96);
        float half = radius * (48f / 36f);
        drawRect.set(cx - half, cy - half, cx + half, cy + half);
        canvas.drawBitmap(badgeAtlas, badgeSource, drawRect, spritePaint);
        String count = group.remaining >= 0 && group.remaining < GROUP_COUNTS.length
            ? GROUP_COUNTS[group.remaining] : Integer.toString(group.remaining);
        float fontSize = radius * (count.length() > 1 ? .82f : .98f);
        paint.setTypeface(typefaceBold);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(fontSize);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(Math.max(2f, radius * .11f));
        paint.setStyle(Paint.Style.STROKE); paint.setColor(INK);
        float baseline = cy - (paint.ascent() + paint.descent()) * .5f;
        canvas.drawText(count, cx, baseline, paint);
        paint.setStyle(Paint.Style.FILL); paint.setColor(WHITE);
        canvas.drawText(count, cx, baseline, paint);
    }

    private void drawOptions(Canvas canvas, RectF area) {
        float gapX = area.width() * .035f;
        float gapY = area.height() * .04f;
        float cardW = (area.width() - gapX * 2f) / 3f;
        float cardH = (area.height() - gapY * 2f) / 3f;
        long now = SystemClock.uptimeMillis();
        boolean shifting = false;
        for (int col = 0; col < columnShifts.length; col++) {
            if (columnShifts[col] != null && now - columnShifts[col].started < 260L) shifting = true;
        }
        for (int i = 0; i < GameEngine.OPTION_COUNT; i++) {
            int row = i / 3, col = i % 3;
            float left = area.left + col * (cardW + gapX), top = area.top + row * (cardH + gapY);
            optionRects[i].set(left, top, left + cardW, top + cardH);
        }
        if (!shifting) {
            drawCachedOptions(canvas, area);
            return;
        }
        drawCachedWells(canvas, area);
        drawOptionFocus(canvas);
        for (int i = 0; i < GameEngine.OPTION_COUNT; i++) {
            int row = i / 3, col = i % 3;
            float left = area.left + col * (cardW + gapX);
            float top = area.top + row * (cardH + gapY);
            RectF card = optionRects[i];
            card.set(left, top, left + cardW, top + cardH);
            GameEngine.Group group = engine.getOption(i);
            boolean selectable = row == 0;
            if (columnShifts[col] != null && now - columnShifts[col].started < 260) continue;
            if (group != null) {
                drawGroupBadge(canvas, card.centerX(), card.centerY(),
                    Math.min(card.height(), card.width()) * (selectable ? .44f : .35f), group);
            }
        }
        int saved = canvas.save();
        canvas.clipRect(area);
        for (int col = 0; col < 3; col++) {
            ColumnShift shift = columnShifts[col];
            if (shift == null) continue;
            float t = Math.min(1f, Math.max(0f, (now - shift.started) / 260f));
            float eased = t * t * (3f - 2f * t);
            for (int row = 0; row < 3; row++) {
                GameEngine.Group moving = row < 2 ? shift.old[row + 1] : shift.incoming;
                if (moving == null) continue;
                RectF target = optionRects[row * 3 + col];
                float startY = row < 2 ? optionRects[(row + 1) * 3 + col].centerY()
                    : target.centerY() + target.height();
                float y = startY + (target.centerY() - startY) * eased;
                float scale = row == 0 ? .35f + .09f * eased : .35f;
                drawGroupBadge(canvas, target.centerX(), y, Math.min(target.height(), target.width()) * scale, moving);
            }
            if (t >= 1f) columnShifts[col] = null;
        }
        canvas.restoreToCount(saved);
    }

    private void drawCachedWells(Canvas canvas, RectF area) {
        int width = Math.max(1, Math.round(area.width())), height = Math.max(1, Math.round(area.height()));
        int signature = 0;
        for (int i = 0; i < 3; i++) if (engine.getOption(i) != null) signature |= 1 << i;
        boolean resize = wellsCache == null || wellsCache.getWidth() != width || wellsCache.getHeight() != height;
        if (resize || signature != wellsCacheSignature) {
            if (resize) {
                wellsCache = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                wellsCacheCanvas.setBitmap(wellsCache);
            } else wellsCache.eraseColor(android.graphics.Color.TRANSPARENT);
            for (int i = 0; i < GameEngine.OPTION_COUNT; i++) {
                RectF card = optionRects[i];
                optionLocal.set(card.left - area.left, card.top - area.top, card.right - area.left, card.bottom - area.top);
                scene.queueWell(wellsCacheCanvas, optionLocal, i < 3 && (signature & (1 << i)) != 0, false);
            }
            wellsCacheSignature = signature;
        }
        canvas.drawBitmap(wellsCache, null, area, null);
    }

    private void drawCachedOptions(Canvas canvas, RectF area) {
        int width = Math.max(1, Math.round(area.width())), height = Math.max(1, Math.round(area.height()));
        int signature = 0;
        for (int i = 0; i < GameEngine.OPTION_COUNT; i++) {
            GameEngine.Group group = engine.getOption(i);
            signature = signature * 31 + (group == null ? 0 : 1 + group.color * 32 + group.remaining);
        }
        boolean resize = optionsCache == null || optionsCache.getWidth() != width || optionsCache.getHeight() != height;
        if (resize || signature != optionsCacheSignature) {
            if (resize) {
                if (optionsCache != null) optionsCache.recycle();
                optionsCache = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                optionsCacheCanvas.setBitmap(optionsCache);
            } else optionsCache.eraseColor(android.graphics.Color.TRANSPARENT);
            for (int i = 0; i < GameEngine.OPTION_COUNT; i++) {
                RectF card = optionRects[i];
                optionLocal.set(card.left - area.left, card.top - area.top, card.right - area.left, card.bottom - area.top);
                GameEngine.Group group = engine.getOption(i);
                boolean selectable = i < 3;
                boolean canStart = group != null;
                scene.queueWell(optionsCacheCanvas, optionLocal, selectable && canStart, false);
                if (group != null) drawGroupBadge(optionsCacheCanvas, optionLocal.centerX(), optionLocal.centerY(),
                    Math.min(optionLocal.width(), optionLocal.height()) * (selectable ? .44f : .35f), group);
            }
            optionsCacheSignature = signature;
        }
        canvas.drawBitmap(optionsCache, null, area, null);
        drawOptionFocus(canvas);
    }

    private void drawOptionFocus(Canvas canvas) {
        if (isTv() && optionAvailable(focusedOption)) {
            RectF card = optionRects[focusedOption];
            float radius = Math.min(card.width(), card.height()) * .19f;
            float stroke = Math.max(2f, Math.min(card.width(), card.height()) * .057f);
            paint.setStyle(Paint.Style.STROKE); paint.setColor(PETROL_DARK); paint.setStrokeWidth(stroke * 1.7f);
            canvas.drawRoundRect(card, radius, radius, paint);
            paint.setColor(LIME); paint.setStrokeWidth(stroke);
            canvas.drawRoundRect(card, radius, radius, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void drawGameOver(Canvas canvas) {
        float min = Math.min(width, height);
        boolean tv = isTv();
        stageRect.set(width * (tv ? .20f : .065f), height * .145f, width * (tv ? .80f : .935f), height * .595f);
        scene.mosaicStage(canvas, stageRect, min * .035f);
        drawAnt(canvas, width * .5f, height * .246f, min * (tv ? .105f : .17f), GameEngine.COLORS[0][0], .4f);
        if (tv) {
            text(canvas, "Poxa, ficamos com fome por sua causa...", width * .5f, height * .387f,
                min * .047f, INK, true);
        } else {
            text(canvas, "Poxa, ficamos com fome", width * .5f, height * .367f, min * .058f, INK, true);
            text(canvas, "por sua causa...", width * .5f, height * .411f, min * .058f, INK, true);
        }
        text(canvas, "Mosaicos limpos: " + engine.getCleaned(), width * .5f, height * .488f,
            min * (tv ? .033f : .044f), INK, false);
        text(canvas, "Recorde: " + engine.getBest(), width * .5f, height * .544f,
            min * (tv ? .033f : .044f), INK, true);
        float bw = Math.min(width * .62f, isTv() ? width * .35f : width * .68f), bh = Math.min(height * .09f, 96f);
        float y = height * .65f;
        float gap = height * .023f;
        playRect.set(width * .5f - bw * .5f, y, width * .5f + bw * .5f, y + bh);
        drawButton(canvas, playRect, engine.hasCheckpoint() ? "Voltar ao marco " + engine.getCheckpoint() : "Nova sequência",
            LIME, true, gameOverFocus == 0 && tv);
        homeRect.set(playRect.left, playRect.bottom + gap, playRect.right, playRect.bottom + gap + bh);
        drawButton(canvas, homeRect, "Voltar ao início", GameEngine.COLORS[2][0], false, gameOverFocus == 1 && tv);
    }

    private void drawCelebration(Canvas canvas) {
        float min = Math.min(width, height);
        long now = SystemClock.uptimeMillis();
        long elapsed = Math.max(0L, now - celebrationStartedAt);
        for (int i = 0; i < 38; i++) {
            float x = (i * 97f + elapsed * (i % 3 + 1) * .12f) % Math.max(1f, width);
            float y = (i * 61f + elapsed * (i % 2 + 1) * .20f) % Math.max(1f, height);
            float size = min * (.012f + (i % 3) * .004f);
            canvas.save();
            canvas.rotate((elapsed / 12f + i * 29f) % 360f, x, y);
            paint.setColor(CONFETTI_COLORS[i % CONFETTI_COLORS.length]); paint.setStyle(Paint.Style.FILL);
            if (i % 4 == 0) canvas.drawCircle(x, y, size * .55f, paint);
            else canvas.drawRoundRect(x - size, y - size * .45f, x + size, y + size * .45f, size * .22f, size * .22f, paint);
            canvas.restore();
        }
        RectF card = celebrationCard;
        card.set(width * .13f, height * .15f, width * .87f, height * .84f);
        scene.mosaicStage(canvas, card, min * .035f);
        text(canvas, "BANQUETE NO FORMIGUEIRO!", width * .5f, height * .27f, min * .034f, GameEngine.COLORS[3][1], true);
        text(canvas, "Mosaico limpo!", width * .5f, height * .405f, min * .084f, INK, true);
        text(canvas, "Cada pedacinho chegou em casa.", width * .5f, height * .485f, min * .033f, SOFT, false);
        for (int i = 0; i < 6; i++) {
            float x = width * (.23f + i * .108f);
            float bounce = (float) Math.sin(elapsed / 145f + i * .85f) * min * .025f;
            drawAnt(canvas, x, height * .66f + bounce, min * .075f, GameEngine.COLORS[i % GameEngine.COLOR_COUNT][0], elapsed / 140f + i * .15f);
        }
        drawCelebrationNest(canvas, width * .5f, height * .77f, min * .12f);
    }

    private void drawCelebrationNest(Canvas canvas, float x, float y, float size) {
        paint.setColor(0xFFB87743); paint.setStyle(Paint.Style.FILL);
        canvas.drawOval(x - size, y - size * .28f, x + size, y + size * .38f, paint);
        paint.setColor(0xFF70432F); canvas.drawOval(x - size * .32f, y - size * .06f, x + size * .32f, y + size * .36f, paint);
        paint.setColor(0xFF658344); paint.setStrokeWidth(Math.max(3f, size * .055f)); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(x - size * .55f, y - size * .10f, x - size * .72f, y - size * .43f, paint);
        canvas.drawLine(x + size * .52f, y - size * .10f, x + size * .70f, y - size * .40f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawPause(Canvas canvas) {
        paint.setColor(0xCC173A45); paint.setStyle(Paint.Style.FILL); canvas.drawRect(0, 0, width, height, paint);
        float bw = Math.min(width * .6f, isTv() ? width * .33f : width * .65f), bh = Math.min(height * .10f, 100f);
        stageRect.set(width * .5f - bw * .58f, height * .27f, width * .5f + bw * .58f, height * .755f);
        scene.mosaicStage(canvas, stageRect, Math.min(width, height) * .031f);
        text(canvas, "Pausado", width / 2f, height * .40f, Math.min(width, height) * .075f, INK, true);
        resumeRect.set(width / 2f - bw / 2f, height * .48f, width / 2f + bw / 2f, height * .48f + bh);
        drawButton(canvas, resumeRect, "Continuar", LIME, true, pauseFocus == 0 && isTv());
        homeRect.set(resumeRect.left, resumeRect.bottom + height * .02f, resumeRect.right,
            resumeRect.bottom + height * .02f + bh);
        drawButton(canvas, homeRect, "Salvar e sair", LIME, false, pauseFocus == 1 && isTv());
    }

    private void drawButton(Canvas canvas, RectF rect, String label, int color, boolean emphasize) {
        drawButton(canvas, rect, label, color, emphasize, false);
    }

    private void drawButton(Canvas canvas, RectF rect, String label, int color, boolean emphasize, boolean focused) {
        scene.control(canvas, rect, color, emphasize, focused);
        paint.setTypeface(typefaceBold);
        float fontSize = rect.height() * .40f;
        paint.setTextSize(fontSize);
        float maxWidth = rect.width() * .86f;
        float measuredWidth = paint.measureText(label);
        if (measuredWidth > maxWidth) {
            fontSize *= maxWidth / measuredWidth;
            paint.setTextSize(fontSize);
        }
        float baseline = rect.centerY() - (paint.ascent() + paint.descent()) * .5f;
        text(canvas, label, rect.centerX(), baseline, fontSize, emphasize ? PETROL_DARK : CREAM, true);
    }

    private void drawSymbol(Canvas canvas, float cx, float cy, float radius, int color, int fill) {
        if (radius < 2f) return;
        paint.setColor(fill); paint.setStyle(Paint.Style.FILL); paint.setStrokeWidth(Math.max(1f, radius * .16f));
        Path p = sharedPath;
        p.reset();
        switch (color) {
            case 0: canvas.drawCircle(cx, cy, radius * .72f, paint); break;
            case 1: p.moveTo(cx, cy - radius); p.lineTo(cx + radius, cy + radius * .72f); p.lineTo(cx - radius, cy + radius * .72f); p.close(); canvas.drawPath(p, paint); break;
            case 2: canvas.drawRoundRect(cx - radius * .75f, cy - radius * .75f, cx + radius * .75f, cy + radius * .75f, radius * .12f, radius * .12f, paint); break;
            case 3: p.moveTo(cx, cy - radius); p.lineTo(cx + radius, cy); p.lineTo(cx, cy + radius); p.lineTo(cx - radius, cy); p.close(); canvas.drawPath(p, paint); break;
            case 4: drawStar(canvas, cx, cy, radius, fill); break;
            case 5: drawPolygon(canvas, cx, cy, radius * .9f, 6, fill); break;
            case 6: p.moveTo(cx, cy - radius); p.quadTo(cx + radius * 1.2f, cy - radius * .15f, cx, cy + radius); p.quadTo(cx - radius * 1.2f, cy - radius * .15f, cx, cy - radius); p.close(); canvas.drawPath(p, paint); break;
            case GameEngine.BLACK_COLOR:
                canvas.drawCircle(cx, cy, radius * .86f, paint);
                drawAntSprite(canvas, cx, cy, radius * .72f, ANT_CREAM_SPRITE, 1);
                break;
            default:
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(2f, radius * .18f));
                p.reset(); p.moveTo(cx - radius, cy + radius * .2f); p.cubicTo(cx - radius * .35f, cy - radius, cx + radius * .35f, cy + radius, cx + radius, cy - radius * .2f); canvas.drawPath(p, paint);
        }
    }

    private void drawPolygon(Canvas canvas, float cx, float cy, float radius, int sides, int color) {
        Path path = sharedPath;
        path.reset();
        for (int i = 0; i < sides; i++) {
            double a = -Math.PI / 2.0 + 2.0 * Math.PI * i / sides;
            float x = cx + (float) Math.cos(a) * radius, y = cy + (float) Math.sin(a) * radius;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close(); paint.setColor(color); paint.setStyle(Paint.Style.FILL); canvas.drawPath(path, paint);
    }

    private void drawStar(Canvas canvas, float cx, float cy, float radius, int color) {
        Path path = sharedPath;
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + Math.PI * i / 5.0;
            float r = i % 2 == 0 ? radius : radius * .45f;
            float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close(); paint.setColor(color); paint.setStyle(Paint.Style.FILL); canvas.drawPath(path, paint);
    }

    private void drawAnt(Canvas canvas, float x, float y, float size, int color, float phase) {
        float swing = (float) Math.sin(phase * Math.PI * 2f) * size * .10f;
        paint.setColor(INK); paint.setStrokeWidth(Math.max(2f, size * .055f)); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStyle(Paint.Style.STROKE);
        Path limbs = sharedPath;
        limbs.reset();
        for (int i = 0; i < LEG_ANCHORS.length; i++) {
            float legSwing = (i % 2 == 0 ? swing : -swing);
            float jointX = x + size * LEG_ANCHORS[i];
            limbs.moveTo(jointX, y + size * .08f);
            limbs.lineTo(jointX - size * .20f, y + size * .28f + legSwing);
            limbs.lineTo(jointX - size * .31f, y + size * .43f + legSwing);
            limbs.moveTo(jointX, y + size * .08f);
            limbs.lineTo(jointX - size * .12f, y - size * .20f);
            limbs.lineTo(jointX - size * .27f, y - size * .34f - legSwing);
        }
        limbs.moveTo(x + size * .31f, y - size * .10f);
        limbs.quadTo(x + size * .37f, y - size * .39f, x + size * .54f, y - size * .39f);
        limbs.moveTo(x + size * .40f, y - size * .05f);
        limbs.quadTo(x + size * .56f, y - size * .32f, x + size * .65f, y - size * .25f);
        canvas.drawPath(limbs, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(INK); canvas.drawCircle(x - size * .30f, y, size * .27f, paint);
        canvas.drawCircle(x - size * .02f, y, size * .19f, paint);
        canvas.drawCircle(x + size * .30f, y, size * .28f, paint);
        paint.setColor(color);
        canvas.drawCircle(x - size * .30f, y, size * .23f, paint);
        canvas.drawCircle(x - size * .02f, y, size * .15f, paint);
        canvas.drawCircle(x + size * .30f, y, size * .24f, paint);
        paint.setColor(0x55FFFFFF); canvas.drawCircle(x - size * .38f, y - size * .08f, size * .055f, paint);
        paint.setColor(WHITE); canvas.drawCircle(x + size * .38f, y - size * .08f, size * .07f, paint);
        paint.setColor(INK); canvas.drawCircle(x + size * .40f, y - size * .08f, size * .032f, paint);
        paint.setColor(0xFF7E3553); canvas.drawCircle(x + size * .52f, y + size * .08f, size * .035f, paint);
    }

    private void drawAntSprite(Canvas canvas, float x, float y, float size, int color, int frame) {
        if (antAtlas == null) {
            antAtlas = Bitmap.createBitmap(ANT_SPRITE_W * (ANT_CREAM_SPRITE + 1),
                ANT_SPRITE_H * ANT_FRAMES, Bitmap.Config.ARGB_8888);
            Canvas atlasCanvas = new Canvas(antAtlas);
            for (int c = 0; c <= ANT_CREAM_SPRITE; c++) {
                int ink = c == ANT_CREAM_SPRITE ? CREAM : GameEngine.COLORS[c][0];
                for (int f = 0; f < ANT_FRAMES; f++) {
                    drawAnt(atlasCanvas, c * ANT_SPRITE_W + ANT_SPRITE_W * .5f,
                        f * ANT_SPRITE_H + ANT_SPRITE_H * .5f, 52f, ink, f / (float) ANT_FRAMES);
                }
            }
        }
        int left = color * ANT_SPRITE_W, top = (frame % ANT_FRAMES) * ANT_SPRITE_H;
        antSource.set(left, top, left + ANT_SPRITE_W, top + ANT_SPRITE_H);
        float halfW = size * (ANT_SPRITE_W / 104f), halfH = size * (ANT_SPRITE_H / 104f);
        antDestination.set(x - halfW, y - halfH, x + halfW, y + halfH);
        canvas.drawBitmap(antAtlas, antSource, antDestination, spritePaint);
    }

    private void text(Canvas canvas, String value, float x, float baseline, float size, int color, boolean bold) {
        text(canvas, value, x, baseline, size, color, bold, Paint.Align.CENTER);
    }

    private void text(Canvas canvas, String value, float x, float baseline, float size, int color, boolean bold,
                      Paint.Align alignment) {
        paint.setStyle(Paint.Style.FILL); paint.setColor(color); paint.setTextAlign(alignment); paint.setTextSize(size);
        paint.setTypeface(bold ? typefaceBold : typefaceNormal);
        canvas.drawText(value, x, baseline, paint);
    }

    private void playSound(String cue) {
        soundManager.play(cue);
    }

    private int activeGroupCount() {
        int count = 0;
        for (int i = 0; i < GameEngine.SLOT_COUNT; i++) if (engine.getSlot(i) != null) count++;
        return count;
    }

    private int touchTarget = -1;

    private int targetAt(float x, float y) {
        if (paused) {
            if (resumeRect.contains(x, y)) return 10;
            if (homeRect.contains(x, y)) return 11;
        } else if (engine.getPhase() == GameEngine.Phase.HOME) {
            if (musicRect.contains(x, y)) return 20;
            if (effectsRect.contains(x, y)) return 21;
            if (engine.hasSavedRun() && continueRect.contains(x, y)) return 22;
            if (playRect.contains(x, y)) return 23;
        } else if (engine.getPhase() == GameEngine.Phase.GAME_OVER) {
            if (playRect.contains(x, y)) return 30;
            if (homeRect.contains(x, y)) return 31;
        } else if (engine.getPhase() == GameEngine.Phase.PLAYING) {
            if (pauseRect.contains(x, y)) return 40;
            for (int i = 0; i < 3; i++) if (optionRects[i].contains(x, y)) return 50 + i;
        }
        return -1;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) { touchTarget = -1; return true; }
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            touchTarget = targetAt(event.getX(), event.getY());
            return true;
        }
        if (event.getActionMasked() != MotionEvent.ACTION_UP) return true;
        float x = event.getX(), y = event.getY();
        int releasedTarget = targetAt(x, y);
        boolean accepted = touchTarget >= 0 && touchTarget == releasedTarget;
        touchTarget = -1;
        if (!accepted) return true;
        if (paused) {
            if (resumeRect.contains(x, y)) paused = false;
            else if (homeRect.contains(x, y)) { paused = false; engine.saveCurrentRun(); engine.showHome(); clearVisuals(); lastSeenPhase = engine.getPhase(); }
            invalidate(); return true;
        }
        if (engine.getPhase() == GameEngine.Phase.HOME) {
            if (musicRect.contains(x, y)) soundManager.toggleMusic();
            else if (effectsRect.contains(x, y)) soundManager.toggleEffects();
            else if (continueRect.contains(x, y) && engine.hasSavedRun()) { clearVisuals(); engine.resumeRun(); lastSeenPhase = engine.getPhase(); }
            else if (playRect.contains(x, y)) startNewRun();
        } else if (engine.getPhase() == GameEngine.Phase.GAME_OVER) {
            if (playRect.contains(x, y)) retryFromGameOver();
            else if (homeRect.contains(x, y)) { engine.showHome(); clearVisuals(); lastSeenPhase = engine.getPhase(); }
        } else if (engine.getPhase() == GameEngine.Phase.PLAYING) {
            if (pauseRect.contains(x, y)) paused = true;
            else for (int i = 0; i < 3; i++) if (optionRects[i].contains(x, y)) { chooseTopOption(i); break; }
        }
        invalidate(); return true;
    }
}
