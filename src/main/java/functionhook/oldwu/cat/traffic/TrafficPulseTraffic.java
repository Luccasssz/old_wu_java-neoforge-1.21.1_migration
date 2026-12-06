package functionhook.oldwu.cat.traffic;

import functionhook.oldwu.cat.CatMatingLogic;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class TrafficPulseTraffic {
    private static final double FLAT_SPEED = 60.0 / 3.6;
    private static final double CHASE_WIDTH = 6;
    private static final double NOTICE_SECONDS = 1.6;
    private static final long FRAME_MAX_AGE_NANOS = 200_000_000L;
    private static volatile Frame latest;

    private TrafficPulseTraffic() {}

    public static void publish(MinecraftServer server, List<Vehicle> vehicles) {
        latest = new Frame(server, System.nanoTime(), List.copyOf(vehicles));
    }

    public static void clear() {
        latest = null;
    }

    public static boolean canHandleImpact(Cat cat) {
        return !vehicles(cat).isEmpty();
    }

    private static List<Vehicle> vehicles(Cat cat) {
        Frame frame = latest;
        if (frame != null && cat.level() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD
            && level.getServer() == frame.server && System.nanoTime() - frame.receivedAt <= FRAME_MAX_AGE_NANOS) {
            return frame.vehicles;
        }
        return List.of();
    }

    public static boolean tryImpact(Cat cat) {
        List<Vehicle> vehicles = vehicles(cat);
        if (vehicles.isEmpty()) {
            return false;
        }
        var catBounds = cat.getBoundingBox();
        Vec3 center = catBounds.getCenter();
        Contacts contacts = ((ContactOwner) cat).oldwu_trafficContacts();
        boolean newLightHit = false;
        boolean forceFlat = false;
        for (Vehicle vehicle : vehicles) {
            if (!vehicle.contacts(catBounds, center)) {
                continue;
            }
            if (vehicle.body.alwaysFlattens || vehicle.speed >= FLAT_SPEED - 1.0e-6) {
                forceFlat = true;
                break;
            }
            newLightHit |= contacts.touch(vehicle.id, cat.tickCount);
        }
        if (!newLightHit && !forceFlat) {
            return false;
        }
        cat.getNavigation().stop();
        if (forceFlat || cat.getRandom().nextBoolean()) {
            CatMatingLogic.enterFlat(cat);
        } else {
            CatMatingLogic.enterDance(cat);
        }
        return true;
    }

    static Approach findApproach(Cat cat, VehicleId trackedVehicle) {
        Approach approach = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (Vehicle vehicle : vehicles(cat)) {
            if (trackedVehicle != null && !trackedVehicle.equals(vehicle.id)) {
                continue;
            }
            double dx = cat.getX() - vehicle.position.x;
            double dz = cat.getZ() - vehicle.position.z;
            double across = Math.abs(vehicle.side(dx, dz));
            if (across > CHASE_WIDTH) {
                continue;
            }
            double along = vehicle.along(dx, dz);
            double deckY = vehicle.position.y + along * vehicle.slope;
            if (Math.abs(cat.getY() - deckY) > 1.5) {
                continue;
            }
            double horizontalSpeed = vehicle.speed / Math.hypot(1, vehicle.slope);
            double untilFront = (along - vehicle.body.halfLength) / horizontalSpeed;
            double untilRear = (along + vehicle.body.halfLength) / horizontalSpeed;
            if (untilFront > NOTICE_SECONDS || untilRear <= 0) {
                continue;
            }
            double score = Math.abs(untilFront) + across * 0.1;
            if (score < bestScore) {
                bestScore = score;
                Vec3 lane = vehicle.position.add(along * vehicle.forwardX, along * vehicle.slope,
                    along * vehicle.forwardZ);
                approach = new Approach(vehicle.id, lane, across - vehicle.body.halfWidth, horizontalSpeed,
                    untilFront, untilRear);
            }
        }
        return approach;
    }

    private record Frame(MinecraftServer server, long receivedAt, List<Vehicle> vehicles) {}

    record Approach(VehicleId vehicleId, Vec3 lane, double distanceToSide, double horizontalSpeed,
                    double untilFront, double untilRear) {
        double timeAt(double fractionAlongBody) {
            return Mth.lerp(fractionAlongBody, untilFront, untilRear);
        }
    }

    public record Body(double halfLength, double halfWidth, double height, boolean alwaysFlattens) {}

    public record VehicleId(long network, int stream, long seed) {}

    public interface ContactOwner {
        Contacts oldwu_trafficContacts();
    }

    public static final class Contacts {
        private final Map<VehicleId, Integer> lastContact = new HashMap<>();

        private boolean touch(VehicleId id, int tick) {
            // Keep a contact through a short gap in render samples without rolling for it again.
            lastContact.values().removeIf(previousTick -> tick - previousTick > 4);
            return lastContact.put(id, tick) == null;
        }
    }

    public record Vehicle(VehicleId id, Vec3 previous, Vec3 position, double forwardX, double forwardZ,
                          double slope, double speed, Body body) {
        private double along(double dx, double dz) {
            return dx * forwardX + dz * forwardZ;
        }

        private double side(double dx, double dz) {
            return -dx * forwardZ + dz * forwardX;
        }

        private boolean contacts(AABB cat, Vec3 center) {
            double radius = body.halfLength + body.halfWidth + Math.max(cat.getXsize(), cat.getZsize()) / 2;
            if (center.x < Math.min(previous.x, position.x) - radius
                || center.x > Math.max(previous.x, position.x) + radius
                || center.z < Math.min(previous.z, position.z) - radius
                || center.z > Math.max(previous.z, position.z) + radius) {
                return false;
            }
            double localHalfLength = (cat.getXsize() * Math.abs(forwardX) + cat.getZsize() * Math.abs(forwardZ)) / 2;
            double localHalfWidth = (cat.getXsize() * Math.abs(forwardZ) + cat.getZsize() * Math.abs(forwardX)) / 2;
            double length = body.halfLength + localHalfLength;
            double width = body.halfWidth + localHalfWidth;
            double halfHeight = cat.getYsize() / 2;
            AABB bounds = new AABB(-length, -0.1 - halfHeight, -width, length, body.height + halfHeight, width);
            Vec3 start = relativeTo(previous, center);
            Vec3 end = relativeTo(position, center);
            return bounds.contains(start) || bounds.contains(end) || bounds.clip(start, end).isPresent();
        }

        private Vec3 relativeTo(Vec3 origin, Vec3 point) {
            double dx = point.x - origin.x;
            double dz = point.z - origin.z;
            double along = along(dx, dz);
            double deckY = origin.y + slope * Mth.clamp(along, -body.halfLength, body.halfLength);
            return new Vec3(along, point.y - deckY, side(dx, dz));
        }
    }
}
