package app.swing;

import java.util.*;

/** Pure-Java rope-swing physics. World units: view is 540 high, y grows downward. */
public class World {
    public static final float MINROPE = 120f, REEL = 40f, PUMP = 170f;
    public static final float G = 1500f, FLOOR = 505f, R = 17f, REACH = 330f, DT = 1f / 240f;

    public static class Anchor { public float x, y0, amp, w, ph; public float y; public float x0, ampX, wX, phX; }
    public static class Star { public float x, y; public boolean got, plane; }
    public static class Cub { public float x, y; public boolean got; }
    public static final float CUB_R = 34f;
    public Cub cub; public boolean cubGot;
    public float windX0, windX1, windA; // wind zone: while flying inside [windX0, windX1] the hero is pushed sideways by windA px/s^2
    public static final int WIND_FROM = 41;
    public static class Flyer { public float x, y, r, y0, amp, w, ph; }
    public static final float INVULN = 1.4f;
    public static final int MAXHITS = 3;
    public static class Hazard { public float x, y, r, y0, amp, w, ph; }

    public int level;
    public float botAngle = 0.75f;
    public float endX;
    public List<Anchor> anchors = new ArrayList<>();
    public List<Star> stars = new ArrayList<>();
    public List<Hazard> hazards = new ArrayList<>();
    public List<Flyer> flyers = new ArrayList<>();
    public float chaseV, chaseX0; public float lavaPad; public boolean bounce; public int bounceSeq; public float pumpK = 1f, reach = REACH, grav = G, pickR = 14f; public boolean shield; public int shieldSeq; public float grace; public int hits; public float invuln, lastHitX, lastHitY; public int hitSeq;

    public float t, px, py, vx, vy;
    public static final float PLANE_T = 2.5f, PLANE_V = 260f, PULL_MIN = 0.25f;
    public boolean planesOn = true, held; public float planeT, pull; public int planeSeq, boostSeq;
    public Anchor rope; public float ropeLen;
    public boolean dead, won, started;
    public int starsGot;
    public String deathReason = "";

    void updateAnchors() {
        for (Anchor a : anchors) { a.y = a.y0 + (a.amp == 0 ? 0 : a.amp * (float) Math.sin(a.w * t + a.ph)); if (a.ampX != 0) a.x = a.x0 + a.ampX * (float) Math.sin(a.wX * t + a.phX); else if (a.x0 != 0) a.x = a.x0; }
        for (Hazard h : hazards) h.y = h.y0 + (h.amp == 0 ? 0 : h.amp * (float) Math.sin(h.w * t + h.ph));
        for (Flyer f : flyers) f.y = f.y0 + f.amp * (float) Math.sin(f.w * t + f.ph);
    }

    public void reset() {
        t = 0; dead = won = started = false; starsGot = 0; cubGot = false; rope = null; planeT = 0; pull = 0; deathReason = ""; hits = 0; invuln = 0; hitSeq = 0; grace = 0;
        for (Star s : stars) s.got = false;
        updateAnchors();
        Anchor a = anchors.get(0);
        ropeLen = 170f; rope = a;
        px = a.x - 120f; py = a.y + (float) Math.sqrt(ropeLen * ropeLen - 120f * 120f);
        vx = 0; vy = 0;
    }

    public Anchor pickAnchor() {
        Anchor best = pickWithin(REACH);
        if (best == null && reach > REACH) best = pickWithin(reach); // long rope only helps when nothing is in normal reach
        return best;
    }

    private Anchor pickWithin(float lim) {
        Anchor best = null; float bestScore = -1e9f;
        for (Anchor a : anchors) {
            float dx = a.x - px, dy = a.y - py;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (dy > -60f || d > lim || dx < -40f) continue;
            float score = -Math.abs(d - 240f) + dx * 0.15f;
            if (score > bestScore) { bestScore = score; best = a; }
        }
        return best;
    }

    public boolean press() {
        if (dead || won) return false;
        started = true; held = true;
        if (planeT > 0) return false;
        if (rope != null) return true;
        Anchor best = pickAnchor();
        if (best == null) return false;
        rope = best;
        float dx = best.x - px, dy = best.y - py;
        ropeLen = (float) Math.sqrt(dx * dx + dy * dy);
        return true;
    }

    /** Releasing after dragging backward while hanging gives a quick forward slingshot. */
    public void release() {
        if (rope != null && pull >= PULL_MIN && planeT <= 0) {
            vx += 300f * pull; vy -= 90f * pull; boostSeq++;
            float sp = (float) Math.sqrt(vx * vx + vy * vy);
            if (sp > 1000f) { vx *= 1000f / sp; vy *= 1000f / sp; }
        }
        pull = 0; rope = null; held = false;
    }

    /** Second chance (rewarded): re-attach to a nearby anchor with a clear spot, restore hits, short grace. Returns false if impossible. */
    public boolean revive() {
        if (!dead || won) return false;
        Anchor pick = null; float bd = 1e9f;
        for (Anchor a : anchors) {
            float nx = a.x - 100f, ny = a.y + (float) Math.sqrt(ropeLen0 * ropeLen0 - 100f * 100f);
            if (a.x < px - 260f || a.x > px + 500f || a.x > endX - 150f || ny + R > FLOOR - 70f) continue;
            boolean clear = true;
            for (Hazard h : hazards) if (Math.abs(h.x - nx) < 160f && Math.abs(h.y - ny) < 160f) clear = false;
            float d = Math.abs(a.x - px); if (clear && d < bd) { bd = d; pick = a; }
        }
        if (pick == null) return false;
        updateAnchors();
        rope = pick; ropeLen = ropeLen0; px = pick.x - 100f; py = pick.y + (float) Math.sqrt(ropeLen0 * ropeLen0 - 100f * 100f);
        if (chaseV > 0) chaseX0 = (pick.x - 100f) - 300f - chaseV * t;
        vx = 110f; vy = 0f; dead = false; deathReason = ""; hits = 0; invuln = INVULN; grace = 1.6f; started = true;
        return true;
    }
    static final float ropeLen0 = 170f;

    public void step(float dt) {
        if (dead || won) return;
        t += dt;
        updateAnchors();
        if (planeT > 0) {
            planeT -= dt; rope = null; pull = 0; grace = Math.max(grace, 0.3f); invuln = Math.max(invuln, 0.3f);
            vx += (Math.max(vx, PLANE_V) - vx) * Math.min(1f, 3f * dt);
            float lift = (py > FLOOR - 120f ? 300f : 0f) - (py < 90f ? 300f : 0f);
            vy += (-vy * 5f - lift) * dt;
            if (planeT <= 0) {
                planeT = 0; grace = Math.max(grace, 0.6f);
                if (held) { Anchor g = pickAnchor(); if (g == null) g = pickWithin(reach * 1.5f); if (g != null) { rope = g; float gx = g.x - px, gy = g.y - py; ropeLen = (float) Math.sqrt(gx * gx + gy * gy); } }
            }
        } else vy += grav * dt;
        if (rope != null) {
            ropeLen = Math.max(MINROPE, ropeLen - REEL * dt);
            float sp = (float) Math.sqrt(vx * vx + vy * vy);
            if (sp > 1f && vx > 0) { vx += vx / sp * PUMP * pumpK * dt; vy += vy / sp * PUMP * pumpK * dt; }
        }
        if (windA != 0 && rope == null && px > windX0 && px < windX1) vx += windA * dt;
        px += vx * dt; py += vy * dt;
        if (rope != null) {
            float dx = px - rope.x, dy = py - rope.y;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d > ropeLen) {
                float nx = dx / d, ny = dy / d;
                px = rope.x + nx * ropeLen; py = rope.y + ny * ropeLen;
                float vn = vx * nx + vy * ny;
                if (vn > 0) { vx -= vn * nx; vy -= vn * ny; }
            }
        }
        for (Star s : stars) if (!s.got) {
            float dx = s.x - px, dy = s.y - py;
            if (dx * dx + dy * dy < (R + pickR) * (R + pickR)) { s.got = true; starsGot++; if (s.plane && planesOn) { planeT = PLANE_T; planeSeq++; rope = null; pull = 0; } }
        }
        if (cub != null && !cubGot) { float dx = cub.x - px, dy = cub.y - py; if (dx * dx + dy * dy < (R + CUB_R) * (R + CUB_R)) cubGot = true; }
        for (Hazard h : hazards) {
            float dx = h.x - px, dy = h.y - py;
            if (grace <= 0 && dx * dx + dy * dy < (R + h.r - 4f) * (R + h.r - 4f)) { if (shield) { shield = false; shieldSeq++; grace = 1.0f; invuln = INVULN; } else { dead = true; deathReason = "hazard"; return; } }
        }
        if (grace > 0) grace = Math.max(0f, grace - dt);
        if (invuln > 0) invuln = Math.max(0f, invuln - dt);
        else for (Flyer f : flyers) {
            float dx = f.x - px, dy = f.y - py;
            if (dx * dx + dy * dy < (R + f.r - 5f) * (R + f.r - 5f)) {
                if (shield) { shield = false; shieldSeq++; invuln = INVULN; break; }
                hits++; hitSeq++; invuln = INVULN; lastHitX = f.x; lastHitY = f.y;
                if (hits >= MAXHITS) { dead = true; deathReason = "hits"; return; }
                break;
            }
        }
        if (planeT <= 0 && py + R > FLOOR + lavaPad) { if (bounce) { bounce = false; bounceSeq++; py = FLOOR - R - 2f; vy = -820f; rope = null; invuln = Math.max(invuln, 0.8f); grace = 0.8f; } else { dead = true; deathReason = "lava"; return; } }
        if (chaseV > 0 && px - R < chaseX()) { dead = true; deathReason = "chase"; return; }
        if (py - R < -80f) { dead = true; deathReason = "sky"; return; }
        if (px >= endX) won = true;
    }

    public float chaseX() { return chaseX0 + chaseV * t; }

    public static class Bot {
        float relAngle;
        public Bot(float relAngle) { this.relAngle = relAngle; }
        public void act(World w) {
            w.planesOn = false; // the bot is the baseline solvability check: levels never need the plane bonus
            if (w.rope == null) {
                if (w.vy > 0 || w.py > 300) w.press();
            } else {
                float dx = w.px - w.rope.x;
                float ang = (float) Math.atan2(dx, w.py - w.rope.y);
                Anchor next = null;
                for (Anchor a : w.anchors) if (a.x > w.rope.x + 60) { next = a; break; }
                boolean forward = w.vx > 0;
                if (forward && ang > relAngle && w.py < w.rope.y + w.ropeLen * 0.95f) w.release();
                else if (next == null && ang > 0.2f) w.release();
            }
        }
    }

    public boolean runBot(float relAngle, float maxTime) {
        reset();
        Bot b = new Bot(relAngle);
        while (!dead && !won && t < maxTime) { b.act(this); step(DT); }
        return won;
    }

    /** Attempt numbers that produced a bot-verified level, precomputed so a phone does not search at runtime. */
    static final int[] ATT = {1,0,0,0,3,0,3,1,0,2,0,0,5,0,1,2,6,10,13,28,24,3,9,20,0,0,26,24,45,31,36,41,2,196,83,10,135,18,70,177,88,14,93,45,211,237,124,115,846,122,333,355,634,398,973,360,193,56,184,597,248,601,324,244,265,213,460,522,916,841,276,77,184,648,86,309,515,398,568,364,108,53,254,1556,258,189,575,17,86,452,1239,572,531,564,333,111,170,241,207,48,1199,1354,1425,368,1094,148,456,457,730,1121,409,157,350,207,747,430,1790,673,75,381};

    public static int findAttempt(int level) {
        for (int attempt = 0; ; attempt++) if (tryMake(level, attempt) != null) return attempt;
    }

    public static World make(int level) {
        if (level >= 1 && level <= ATT.length) {
            World w = tryMake(level, ATT[level - 1]);
            if (w != null) return w;
        }
        for (int attempt = 0; ; attempt++) {
            World w = tryMake(level, attempt);
            if (w != null) return w;
        }
    }

    public static final int FLYER_FROM = 31;

    /** Experimental: some anchors also slide sideways. Kept only if the bot still wins without hits; amplitude shrinks until it does. */
    static void addSlides(World w, int level, float used) {
        int n = w.anchors.size();
        for (int seed = 0; seed < 4; seed++) {
            Random sr = new Random(level * 271828L + seed * 977L + 3);
            float[] pick = new float[n], amp = new float[n], ww = new float[n], ph = new float[n];
            for (int i = 0; i < n; i++) { pick[i] = sr.nextFloat(); amp[i] = 38f + sr.nextFloat() * 32f; ww[i] = 0.9f + sr.nextFloat() * 0.9f; ph[i] = sr.nextFloat() * 6.28f; }
            for (float sc : new float[]{1f, 0.75f, 0.5f}) {
                int cnt = 0;
                for (int i = 0; i < n; i++) {
                    Anchor a = w.anchors.get(i);
                    if (i >= 2 && i < n - 1 && pick[i] < 0.45f) { a.ampX = amp[i] * sc; a.wX = ww[i]; a.phX = ph[i]; cnt++; } else { a.ampX = 0; }
                }
                if (cnt == 0) continue;
                w.reset();
                if (w.runBot(used, 120f) && w.hits == 0) return;
            }
        }
        for (Anchor a : w.anchors) { a.ampX = 0; a.x = a.x0; }
    }

    public static boolean hasSlides(World w) { for (Anchor a : w.anchors) if (a.ampX != 0) return true; return false; }

    /** Experimental chase: a lava wall advances from behind. Speed is chosen so the bot keeps a safe gap. */
    static void addChase(World w, float used) {
        // Calibrate the wall speed on the baseline run: plane stars are a player bonus, not part of the pace.
        boolean[] pl = new boolean[w.stars.size()];
        for (int i = 0; i < pl.length; i++) { pl[i] = w.stars.get(i).plane; w.stars.get(i).plane = false; }
        addChase0(w, used);
        for (int i = 0; i < pl.length; i++) w.stars.get(i).plane = pl[i];
        w.reset();
    }
    static void addChase0(World w, float used) {
        w.reset(); w.chaseV = 0;
        if (!w.runBot(used, 120f)) return;
        float tw = w.t, start = 100f, avg = (w.endX - start) / tw;
        for (float k : new float[]{0.6f, 0.5f, 0.4f}) {
            w.chaseV = avg * k; w.chaseX0 = start - 330f; w.reset();
            Bot b = new Bot(used); float minGap = 1e9f;
            while (!w.dead && !w.won && w.t < 120f) { b.act(w); w.step(DT); minGap = Math.min(minGap, w.px - w.chaseX()); }
            if (w.won && w.hits == 0 && minGap > 220f) return;
        }
        w.chaseV = 0;
    }


    /** Side-route cub: a caged cub hangs on a flight the bot can really complete (another release angle) that leaves the main line. Pure addition: physics and base layouts are untouched. */
    public static final int CUB_FROM = 3;
    static List<float[]> samplePath(World w, float ang) {
        List<float[]> out = new ArrayList<>(); w.reset(); Bot b = new Bot(ang); int k = 0;
        while (!w.dead && !w.won && w.t < 120f) { b.act(w); w.step(DT); if (k++ % 6 == 0) out.add(new float[]{w.px, w.py}); }
        return (w.won && w.hits == 0) ? out : null;
    }
    static void addCub(World w, float used) {
        w.cub = null;
        List<float[]> main = samplePath(w, used);
        if (main == null) return;
        float bestD = 0; float[] best = null;
        for (int ai = 0; ai < 18; ai++) {
            float ang = 0.4f + 0.05f * ai;
            if (Math.abs(ang - used) < 0.04f) continue;
            List<float[]> alt = samplePath(w, ang);
            if (alt == null) continue;
            for (int i = (int) (alt.size() * 0.2f); i < (int) (alt.size() * 0.8f); i++) {
                float[] q = alt.get(i);
                if (q[0] < 400f || q[0] > w.endX - 300f || q[1] < 60f || q[1] > FLOOR - 90f) continue;
                float md = 1e9f; for (float[] m : main) md = Math.min(md, (float) Math.hypot(m[0] - q[0], m[1] - q[1]));
                boolean ok = md >= 65f;
                for (Hazard h : w.hazards) if (Math.abs(h.x - q[0]) < 80f && Math.abs(h.y0 - q[1]) < h.amp + 80f) ok = false;
                for (Flyer f : w.flyers) if (Math.abs(f.x - q[0]) < 90f && Math.abs(f.y0 - q[1]) < f.amp + 90f) ok = false;
                for (Star s : w.stars) if (Math.hypot(s.x - q[0], s.y - q[1]) < 50f) ok = false;
                if (ok && md > bestD) { bestD = md; best = q; }
            }
        }
        if (best != null) { Cub c = new Cub(); c.x = best[0]; c.y = best[1]; w.cub = c; }
        w.reset();
    }


    /** Late-stage variety: a wind zone over part of the course. Kept only if the bot still wins with no hits, at least half the stars, and the zone really changes the flight. */
    static void addWind(World w, int level, float used) {
        Random wr = new Random(level * 4099L + 17);
        float span = w.endX - 600f;
        for (int tries = 0; tries < 6; tries++) {
            float x0 = 400f + wr.nextFloat() * span * 0.5f, len = 500f + wr.nextFloat() * 500f;
            for (float a : new float[]{300f, 200f, 120f}) {
                for (int sign = 0; sign < 2; sign++) {
                    float sg = ((tries + sign) % 2 == 0) ? 1f : -1f;
                    w.windX0 = x0; w.windX1 = Math.min(w.endX - 200f, x0 + len); w.windA = a * sg;
                    w.reset(); w.runBot(used, 120f);
                    if (w.won && w.hits == 0 && w.starsGot >= w.stars.size() / 2) {
                        // the zone must matter: the same bot without wind must fly a different line
                        float endT = w.t; float wa = w.windA; w.windA = 0; w.reset(); w.runBot(used, 120f); float t0 = w.t; w.windA = wa;
                        if (Math.abs(t0 - endT) > 0.04f) { w.reset(); return; }
                    }
                }
            }
        }
        w.windA = 0; w.windX0 = w.windX1 = 0; w.reset();
    }

    static World tryMake(int level, int attempt) {
        Random rnd = new Random(level * 7919L + attempt * 104729L + 5);
        World w = new World();
        w.planesOn = false; // level generation and pace calibration use the baseline run
        w.level = level;
        float d = Math.min(1f, (level - 1) / 59f);
        int count = 8 + Math.min(level, 22);
        float x = 220f;
        float minGap = 215f + 20f * d, maxGap = 255f + 105f * d;
        if (attempt > 30) { maxGap -= 4f * (attempt - 30); if (maxGap < minGap + 10f) maxGap = minGap + 10f; }
        for (int i = 0; i < count; i++) {
            Anchor a = new Anchor();
            a.x = x; a.x0 = x;
            a.y0 = 70f + rnd.nextFloat() * (90f + 90f * d);
            if (level >= 8 && i > 1 && rnd.nextFloat() < 0.2f + 0.4f * d) {
                a.amp = 18f + 30f * d * rnd.nextFloat(); a.w = 1.1f + rnd.nextFloat() * 1.2f; a.ph = rnd.nextFloat() * 6.28f;
            }
            w.anchors.add(a);
            x += minGap + rnd.nextFloat() * (maxGap - minGap);
        }
        w.endX = x + 120f;
        w.reset();
        List<float[]> path = new ArrayList<>();
        boolean ok = false;
        float[] angles = {0.75f, 0.9f, 0.6f, 1.05f};
        float used = 0.75f;
        for (float ang : angles) {
            path.clear(); w.reset(); Bot b = new Bot(ang); int k = 0;
            while (!w.dead && !w.won && w.t < 120f) { b.act(w); w.step(DT); if (k++ % 30 == 0) path.add(new float[]{w.px, w.py}); }
            if (w.won) { ok = true; used = ang; break; }
        }
        if (!ok) return null;
        int ns = 8 + Math.min(level / 3, 6);
        for (int i = 0; i < ns; i++) {
            float[] p = path.get((int) ((i + 0.5f) / ns * (path.size() - 1)));
            Star s = new Star(); s.x = p[0] + (rnd.nextFloat() - .5f) * 40f; s.y = Math.min(p[1] + (rnd.nextFloat() - .5f) * 40f, FLOOR - 60f);
            s.plane = i % 4 == 3; w.stars.add(s);
        }
        int nh = level < 4 ? 0 : Math.min(2 + (level - 4) / 5, 12);
        for (int i = 0; i < nh; i++) {
            float[] p = path.get(Math.min(path.size() - 2, 4 + (int) (rnd.nextFloat() * (path.size() - 8))));
            float ang = rnd.nextFloat() * 6.28f, off = 60f + rnd.nextFloat() * 50f;
            Hazard h = new Hazard(); h.r = 17f + rnd.nextFloat() * 8f;
            h.x = p[0] + (float) Math.cos(ang) * off; h.y = Math.max(40f, Math.min(FLOOR - 90f, p[1] + (float) Math.sin(ang) * off));
            h.y0 = h.y;
            if (level >= 21 && rnd.nextFloat() < 0.25f + 0.35f * d) { h.amp = 18f + 14f * rnd.nextFloat(); h.w = 1.2f + rnd.nextFloat() * 1.3f; h.ph = rnd.nextFloat() * 6.28f; }
            w.hazards.add(h);
        }
        w.botAngle = used;
        if (!w.runBot(used, 120f)) return null;
        if (level >= FLYER_FROM) {
            // aerial obstacles: separate RNG so the base layout and its star ratings never change; placed only where the bot's own flight never touches them
            List<float[]> tp = new ArrayList<>();
            w.reset(); Bot b2 = new Bot(used); int k2 = 0;
            while (!w.dead && !w.won && w.t < 120f) { b2.act(w); w.step(DT); if (k2++ % 6 == 0) tp.add(new float[]{w.t, w.px, w.py}); }
            Random fr = new Random(level * 31337L + 11);
            int nf = Math.min(2 + (level - FLYER_FROM) / 6, 8);
            for (int i = 0; i < nf; i++) {
                for (int tries = 0; tries < 40; tries++) {
                    float[] q = tp.get(3 + fr.nextInt(Math.max(1, tp.size() - 6)));
                    Flyer f = new Flyer(); f.r = 20f + fr.nextFloat() * 6f;
                    float ang = fr.nextFloat() * 6.28f, off = 62f + fr.nextFloat() * 48f;
                    f.x = q[1] + (float) Math.cos(ang) * off * 1.3f; f.y0 = Math.max(50f, Math.min(FLOOR - 110f, q[2] + (float) Math.sin(ang) * off));
                    f.amp = 20f + fr.nextFloat() * 28f; f.w = 1.3f + fr.nextFloat() * 1.4f; f.ph = fr.nextFloat() * 6.28f;
                    boolean clear = true;
                    for (float[] sm : tp) {
                        float fy = f.y0 + f.amp * (float) Math.sin(f.w * sm[0] + f.ph);
                        float dx = f.x - sm[1], dy = fy - sm[2], lim = R + f.r + 26f;
                        if (dx * dx + dy * dy < lim * lim) { clear = false; break; }
                    }
                    for (Flyer o : w.flyers) if (Math.abs(o.x - f.x) < 90f) clear = false;
                    for (Hazard h : w.hazards) if (Math.abs(h.x - f.x) < 60f && Math.abs(h.y0 - f.y0) < 90f) clear = false;
                    if (clear) { w.flyers.add(f); break; }
                }
            }
            w.reset();
            if (!w.runBot(used, 120f) || w.hits != 0) w.flyers.clear();
        }
        if (w.starsGot < ns / 2) return null;
        if (level >= 11 && level <= 40) addSlides(w, level, used);
        if (level >= 10 && level % 10 == 0) addChase(w, used);
        if (level >= WIND_FROM && level % 10 != 0) addWind(w, level, used);
        if (level >= CUB_FROM) addCub(w, used);
        w.planesOn = true;
        w.reset();
        return w;
    }
}
