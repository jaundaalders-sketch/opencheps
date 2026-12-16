package com.opencheps.engine;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.util.Log;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Robust Stockfish UCI engine wrapper.
 *
 * Uses a dedicated daemon reader thread that drains stdout into a
 * LinkedBlockingQueue so the analysis thread never blocks indefinitely
 * on readLine(). All reads are bounded via timed poll(). On analysis
 * timeout the engine is sent "stop" and terminated if it fails to
 * return a bestmove within the grace period; the next start() call
 * cleanly restarts the engine.
 */
public class StockfishEngine {

    /** A single principal variation returned by the engine. */
    public static class Pv {
        public final String uci;
        public final int cp;
        public final boolean mate;
        public Pv(String uci, int cp, boolean mate) {
            this.uci = uci; this.cp = cp; this.mate = mate;
        }
    }

    private static final String TAG = "OC/Engine";
    private static final String EOF_TOKEN = "__OC_EOF__";
    private static final int HANDSHAKE_TIMEOUT_MS = 6000;
    private static final long ANALYSIS_SLACK_MS = 5000;
    private static final long BESTMOVE_GRACE_MS = 1500;
    private static final int DEFAULT_MULTI_PV = 3;
    private static final int THREADS = 2;
    private static final int HASH_MB = 48;
    private static final int MOVE_OVERHEAD_MS = 100;
    private static final long POLL_MS = 50;

    private Process proc;
    private BufferedWriter in;
    private Thread readerThread;
    private LinkedBlockingQueue\u003cString&gt; lines;
    private volatile boolean running;
    private volatile boolean ready;
    private volatile int currentMultiPv = 0;

    /**
     * Starts the engine. Safe to call on every service start; restarts
     * cleanly if a previous session failed or was terminated.
     */
    public synchronized void start(Context ctx) throws Exception {
        if (ready && proc != null && proc.isAlive()) return;
        cleanupProcess();
        try {
            ApplicationInfo ai = ctx.getApplicationInfo();
            File bin = new File(ai.nativeLibraryDir, "libstockfish.so");
            if (!bin.exists()) {
                throw new RuntimeException("Stockfish native lib missing at " + bin);
            }

            ProcessBuilder pb = new ProcessBuilder(bin.getAbsolutePath());
            pb.redirectErrorStream(true);
            pb.directory(ctx.getFilesDir());
            proc = pb.start();

            in = new BufferedWriter(new OutputStreamWriter(
                    proc.getOutputStream(), StandardCharsets.UTF_8));
            lines = new LinkedBlockingQueue\u003c>();
            running = true;
            currentMultiPv = 0;
            ready = false;
            startDaemonReader();

            send("uci");
            awaitToken("uciok", HANDSHAKE_TIMEOUT_MS);
            send("setoption name Threads value " + THREADS);
            send("setoption name Hash value " + HASH_MB);
            send("setoption name Move Overhead value " + MOVE_OVERHEAD_MS);
            send("setoption name UCI_LimitStrength value false");
            send("setoption name Ponder value false");
            setMultiPv(DEFAULT_MULTI_PV);
            send("isready");
            awaitToken("readyok", HANDSHAKE_TIMEOUT_MS);

            ready = true;
            Log.i(TAG, "Stockfish ready: " + bin.getAbsolutePath());
        } catch (Exception e) {
            Log.e(TAG, "start() failed, cleaning up partial state", e);
            cleanupProcess();
            throw e;
        }
    }

    /** Dedicated daemon thread: the only thread that ever calls readLine(). */
    private void startDaemonReader() {
        final BufferedReader out = new BufferedReader(new InputStreamReader(
                proc.getInputStream(), StandardCharsets.UTF_8));
        readerThread = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String line;
                    while ((line = out.readLine()) != null) {
                        lines.offer(line);
                        if (!running) break;
                    }
                } catch (Exception ignored) {
                    // stream closed or process died
                } finally {
                    lines.offer(EOF_TOKEN);
                    running = false;
                }
            }
        }, "Stockfish-Reader");
        readerThread.setDaemon(true);
        readerThread.start();
    }

    private void setMultiPv(int n) throws Exception {
        if (n != currentMultiPv) {
            send("setoption name MultiPV value " + n);
            currentMultiPv = n;
        }
    }

    /**
     * Analyzes the given FEN and returns up to multiPv principal variations.
     * The analysis deadline is movetimeMs + 5000ms; on timeout a "stop" is
     * sent and the process is terminated if no bestmove arrives within
     * 1500ms. The engine can be restarted via start() afterwards.
     *
     * @param fen        non-empty FEN string
     * @param movetimeMs search budget in milliseconds
     * @param multiPv    number of PVs requested (defaults to 3 if not positive)
     * @return list of Pv results, ordered by principal variation index
     * @throws Exception if analysis fails or the engine becomes unresponsive
     */
    public synchronized List\u003cPv&gt; topMoves(String fen, int movetimeMs, int multiPv) throws Exception {
        if (!ready) throw new IllegalStateException("engine not started");
        if (fen == null || fen.trim().isEmpty()) {
            throw new IllegalArgumentException("FEN must not be empty");
        }
        if (movetimeMs \u003c= 0) {
            throw new IllegalArgumentException("movetimeMs must be positive");
        }
        if (multiPv \u003c= 0) multiPv = DEFAULT_MULTI_PV;
        setMultiPv(multiPv);
        drain();

        send("ucinewgame");
        send("position fen " + fen.trim());
        send("go movetime " + movetimeMs);

        long deadline = System.currentTimeMillis() + movetimeMs + ANALYSIS_SLACK_MS;
        String[] best = new String[multiPv + 1];
        int[] scores = new int[multiPv + 1];
        boolean[] mates = new boolean[multiPv + 1];

        boolean gotBestmove = false;
        while (!gotBestmove && System.currentTimeMillis() \u003c deadline) {
            String line = lines.poll(POLL_MS, TimeUnit.MILLISECONDS);
            if (line == null) continue;
            if (EOF_TOKEN.equals(line)) {
                cleanupProcess();
                throw new RuntimeException("engine exited during analysis");
            }
            if (line.startsWith("bestmove")) {
                gotBestmove = true;
                break;
            }
            if (!line.startsWith("info ") || !line.contains(" pv ")) continue;
            parseInfo(line, multiPv, best, scores, mates);
        }

        if (!gotBestmove) {
            Log.w(TAG, "no bestmove by deadline; sending stop");
            sendBestEffort("stop");
            long grace = System.currentTimeMillis() + BESTMOVE_GRACE_MS;
            while (!gotBestmove && System.currentTimeMillis() \u003c grace) {
                String line = lines.poll(POLL_MS, TimeUnit.MILLISECONDS);
                if (line == null) continue;
                if (EOF_TOKEN.equals(line)) break;
                if (line.startsWith("bestmove")) {
                    gotBestmove = true;
                    break;
                }
            }
        }

        if (!gotBestmove) {
            Log.w(TAG, "no bestmove after stop grace; terminating engine");
            cleanupProcess();
            throw new RuntimeException("analysis timed out; engine terminated, restart via start()");
        }

        List\u003cPv&gt; result = new ArrayList\u003c>();
        for (int i = 1; i \u003c= multiPv; i++) {
            if (best[i] != null) {
                result.add(new Pv(best[i], scores[i], mates[i]));
            }
        }
        return result;
    }

    /** Parses an info line for multipv, cp/mate score, and first PV move. */
    private static void parseInfo(String line, int mPv,
                                  String[] best, int[] scores, boolean[] mates) {
        int idx = 1;
        int cp = 0;
        boolean mate = false;
        String pv = null;
        String[] tok = line.split("\\\\s+");
        for (int i = 0; i \u003c tok.length - 1; i++) {
            switch (tok[i]) {
                case "multipv":
                    idx = parseInt(tok[i + 1], 1);
                    break;
                case "cp":
                    cp = parseInt(tok[i + 1], 0);
                    break;
                case "mate": {
                    int m = parseInt(tok[i + 1], 0);
                    mate = true;
                    cp = m > 0 ? 100000 - m : -100000 - m;
                    break;
                }
                case "pv":
                    pv = tok[i + 1];
                    break;
                default:
                    break;
            }
        }
        if (pv != null && isValidUciMove(pv) && idx >= 1 && idx \u003c= mPv) {
            best[idx] = pv;
            scores[idx] = cp;
            mates[idx] = mate;
        }
    }

    /** Validates basic UCI move syntax (e.g. "e2e4", "e7e8q"). */
    private static boolean isValidUciMove(String move) {
        if (move == null || move.length() \u003c 4) return false;
        char f = move.charAt(0), r = move.charAt(1);
        char tf = move.charAt(2), tr = move.charAt(3);
        boolean fromOk = f >= 'a' && f \u003c= 'h' && r >= '1' && r \u003c= '8';
        boolean toOk = tf >= 'a' && tf \u003c= 'h' && tr >= '1' && tr \u003c= '8';
        if (!fromOk || !toOk) return false;
        if (move.length() > 4) {
            char promo = move.charAt(4);
            if (promo != 'q' && promo != 'r' && promo != 'b' && promo != 'n') return false;
            if (move.length() > 5) return false;
        }
        return true;
    }

    private int parseInt(String s, int dflt) {
        try { return Integer.parseInt(s); } catch (Exception e) { return dflt; }
    }

    /** Waits for a line containing the given token, using timed poll. */
    private void awaitToken(String token, long timeoutMs) throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() \u003c deadline) {
            String line = lines.poll(POLL_MS, TimeUnit.MILLISECONDS);
            if (line == null) continue;
            if (EOF_TOKEN.equals(line)) {
                throw new RuntimeException("engine exited while waiting for " + token);
            }
            if (line.contains(token)) return;
        }
        throw new RuntimeException("Timed out waiting for: " + token);
    }

    private void drain() {
        if (lines == null) return;
        lines.clear();
    }

    private void send(String cmd) throws Exception {
        in.write(cmd);
        in.write("\\n");
        in.flush();
    }

    private void sendBestEffort(String cmd) {
        try {
            in.write(cmd);
            in.write("\\n");
            in.flush();
        } catch (Exception ignored) {
            // engine may already be dead
        }
    }

    /** Destroys the process and releases all I/O resources. */
    private void cleanupProcess() {
        running = false;
        ready = false;
        if (in != null) {
            try { in.close(); } catch (Exception ignored) {}
            in = null;
        }
        if (readerThread != null) {
            try { readerThread.interrupt(); } catch (Exception ignored) {}
            readerThread = null;
        }
        if (proc != null) {
            try { proc.destroy(); } catch (Exception ignored) {}
            proc = null;
        }
        if (lines != null) {
            lines.clear();
            lines = null;
        }
    }

    /** Gracefully stops the engine. */
    public synchronized void stop() {
        ready = false;
        sendBestEffort("stop");
        sendBestEffort("quit");
        cleanupProcess();
    }
                        }
