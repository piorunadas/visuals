package pl.aurora.visuals;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

public final class Effects {
    private static class Circle {
        final Vec3d pos;
        int age;
        Circle(Vec3d pos) { this.pos = pos; }
    }

    private static final List<Circle> circles = new ArrayList<>();
    private static final Deque<Vec3d> trail = new ArrayDeque<>();
    private static LivingEntity target;
    private static int targetTicks;
    private static boolean wasOnGround = true;

    public static void setTarget(LivingEntity e) {
        target = e;
        targetTicks = 60;
    }

    public static void tick(MinecraftClient mc) {
        if (mc.player == null) {
            circles.clear();
            trail.clear();
            target = null;
            return;
        }
        if (mc.isPaused()) return;

        boolean onGround = mc.player.isOnGround();
        if (Settings.jumpCircles && wasOnGround && !onGround && mc.player.getVelocity().y > 0) {
            circles.add(new Circle(mc.player.getPos()));
        }
        wasOnGround = onGround;

        Iterator<Circle> it = circles.iterator();
        while (it.hasNext()) {
            if (++it.next().age > 20) it.remove();
        }

        trail.addFirst(mc.player.getPos());
        while (trail.size() > 15) trail.removeLast();

        if (targetTicks > 0) targetTicks--;
        if (target != null && (targetTicks == 0 || !target.isAlive())) target = null;
    }

    public static void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || ctx.consumers() == null || ctx.matrixStack() == null) return;

        float delta = ctx.tickCounter().getTickDelta(false);
        Vec3d cam = ctx.camera().getPos();
        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getDebugQuads());
        ctx.matrixStack().push();
        ctx.matrixStack().translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();

        for (Circle c : circles) {
            float t = Math.min(1f, (c.age + delta) / 20f);
            ring(vc, m, c.pos.add(0, 0.02, 0), 0.3 + t * 1.2, 0.12, (int) (220 * (1 - t)));
        }

        if (Settings.targetRing && target != null) {
            double wave = (Math.sin((mc.player.age + delta) * 0.2) + 1) / 2;
            Vec3d p = target.getLerpedPos(delta).add(0, wave * target.getHeight(), 0);
            ring(vc, m, p, target.getWidth() * 0.8, 0.07, 220);
        }

        if (Settings.trail && trail.size() > 1) {
            Vec3d prev = null;
            int i = 0;
            for (Vec3d p : trail) {
                if (prev != null && prev.squaredDistanceTo(p) < 16) {
                    int a = 150 * (trail.size() - i) / trail.size();
                    quad(vc, m, a, prev.add(0, 0.1, 0), p.add(0, 0.1, 0),
                            p.add(0, 0.5, 0), prev.add(0, 0.5, 0));
                }
                prev = p;
                i++;
            }
        }

        if (Settings.chinaHat && !mc.options.getPerspective().isFirstPerson()) {
            Vec3d base = mc.player.getLerpedPos(delta).add(0, mc.player.getHeight() + 0.02, 0);
            Vec3d top = base.add(0, 0.3, 0);
            for (int i = 0; i < 40; i++) {
                quad(vc, m, 160, top, point(base, 0.6, i, 40), point(base, 0.6, i + 1, 40), top);
            }
        }

        if (Settings.halo && !mc.options.getPerspective().isFirstPerson()) {
            Vec3d head = mc.player.getLerpedPos(delta).add(0, mc.player.getHeight() + 0.45, 0);
            ring(vc, m, head, 0.3, 0.07, 230);
        }

        ctx.matrixStack().pop();
    }

    private static Vec3d point(Vec3d c, double r, int i, int n) {
        double a = Math.PI * 2 * i / n;
        return c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
    }

    private static void ring(VertexConsumer vc, Matrix4f m, Vec3d c, double r, double width, int alpha) {
        for (int i = 0; i < 48; i++) {
            quad(vc, m, alpha, point(c, r, i, 48), point(c, r + width, i, 48),
                    point(c, r + width, i + 1, 48), point(c, r, i + 1, 48));
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, int alpha, Vec3d... points) {
        for (Vec3d p : points) {
            int argb = (alpha << 24) | Settings.rgb((p.x + p.z) * 2);
            vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(argb);
        }
    }
}
