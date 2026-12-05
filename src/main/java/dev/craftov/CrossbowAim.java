package dev.craftov;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** BlockOrchestra's crossbow firing table and three-pass flight-time lead, evaluated server-side. */
final class CrossbowAim {
    static final float SPEED = 3.15F;
    static final float INACCURACY = 2;
    static final double MUZZLE_OFFSET = -0.1F;
    static final SuppressionAim FLIGHT = new SuppressionAim(SPEED, 0.05, 0.99F);
    private static final Table TABLE = loadTable();

    record Shot(float pitch, float yaw, double ticks) {
        Vec3 direction() {
            return Vec3.directionFromRotation(pitch, yaw);
        }
    }

    private record Table(float v0, double distanceStart, double distanceStep, int distanceCount,
                         double heightStart, double heightStep, int heightCount, float[] pitch, float[] time) {
        Shot lookup(Vec3 offset) {
            double distance = offset.horizontalDistance();
            double column = (distance - distanceStart) / distanceStep;
            double row = (offset.y - heightStart) / heightStep;
            float yaw = (float) Math.toDegrees(Math.atan2(-offset.x, offset.z));
            // The upstream generator rounds a first-tick crossing up to one whole tick.
            // Solve those shots directly, as well as steep shots beyond the table edges.
            if (distance > SPEED + distanceStep && column >= 0 && column <= distanceCount - 1
                    && row >= 0 && row <= heightCount - 1) {
                int x = Math.min((int) column, distanceCount - 2);
                int y = Math.min((int) row, heightCount - 2);
                int i = x * heightCount + y;
                int j = i + heightCount;
                if (pitch[i] < 999 && pitch[i + 1] < 999 && pitch[j] < 999 && pitch[j + 1] < 999) {
                    double dx = column - x;
                    double dy = row - y;
                    return new Shot((float) Mth.lerp2(dx, dy, pitch[i], pitch[j], pitch[i + 1], pitch[j + 1]),
                            yaw, Mth.lerp2(dx, dy, time[i], time[j], time[i + 1], time[j + 1]));
                }
            }
            var trajectory = FLIGHT.trajectory(Vec3.ZERO, offset, Vec3.ZERO, 100);
            if (trajectory == null) return null;
            var direction = trajectory.direction();
            float elevation = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
            return new Shot(elevation, yaw, trajectory.travelTicks());
        }
    }

    static Shot solve(Vec3 muzzle, Vec3 target, Vec3 movement) {
        var offset = target.subtract(muzzle);
        var shot = TABLE.lookup(offset);
        if (movement.lengthSqr() > 0) {
            for (int i = 0; i < 2 && shot != null; i++) {
                shot = TABLE.lookup(offset.add(movement.scale(shot.ticks)));
            }
        }
        return shot;
    }

    private static Table loadTable() {
        try (var stream = Objects.requireNonNull(CrossbowAim.class.getResourceAsStream("crossbow_firing_table.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var table = new Gson().fromJson(reader, Table.class);
            if (table.v0 != SPEED || table.pitch.length != table.distanceCount * table.heightCount
                    || table.time.length != table.pitch.length) throw new IllegalStateException("Invalid crossbow firing table");
            return table;
        } catch (IOException e) {
            throw new IllegalStateException("Could not read crossbow firing table", e);
        }
    }
}
