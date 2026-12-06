package functionhook.oldwu.client.traffic;

import functionhook.oldwu.Old_Wu_java;
import functionhook.oldwu.cat.traffic.TrafficPulseTraffic;
import functionhook.oldwu.cat.traffic.TrafficPulseTraffic.Body;
import functionhook.oldwu.cat.traffic.TrafficPulseTraffic.Vehicle;
import functionhook.oldwu.cat.traffic.TrafficPulseTraffic.VehicleId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = Old_Wu_java.MOD_ID, value = Dist.CLIENT)
public final class TrafficPulseCapture {
    // Only the render thread accesses the two samples. The server receives an immutable copy.
    private static Frame current;
    private static Frame previous;
    private static Object sampledNetwork;
    private static long networkId;

    private TrafficPulseCapture() {}

    public static void begin() {
        Minecraft client = Minecraft.getInstance();
        var server = client.getSingleplayerServer();
        ClientLevel level = client.level;
        if (server == null || server.isPublished() || level == null || level.dimension() != Level.OVERWORLD) {
            clear();
            return;
        }
        long tick = level.getGameTime();
        if (!client.isPaused() && (previous == null || previous.server != server || previous.tick != tick)) {
            current = new Frame(server, level, tick, client.gameRenderer.getMainCamera().getPosition().y);
        }
    }

    public static void nextStream(Object network) {
        if (current == null) {
            return;
        }
        if (network != sampledNetwork) {
            sampledNetwork = network;
            networkId++;
        }
        // Route IDs can hash to the same seed. The stream's order is fixed within this network.
        current.networkId = networkId;
        current.streamIndex++;
    }

    public static void tagVehicle(double seconds, double routeTime, long seed) {
        if (current != null) {
            current.seconds = seconds;
            current.routeTime = routeTime;
            current.seed = seed;
        }
    }

    public static boolean isCapturing() {
        return current != null;
    }

    public static void capture(double x, double y, double z, double forwardX, double forwardZ, double slope,
                               double distance, double boundary, float strength, Enum<?> vehicle) {
        // Match the near-model pass before its frustum check, so turning the camera cannot erase a car.
        if (current == null || current.networkId == 0 || strength < 0.32F
            || Math.hypot(distance, y - current.cameraY) >= boundary
            || !current.level.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4)) {
            return;
        }
        double horizontalLength = Math.hypot(forwardX, forwardZ);
        if (horizontalLength > 0.001) {
            var id = new VehicleId(current.networkId, current.streamIndex, current.seed);
            current.cars.put(id, new Sample(new Vec3(x, y, z), forwardX / horizontalLength,
                forwardZ / horizontalLength, slope, current.routeTime, bodyOf(vehicle.name()), null));
        }
    }

    public static void captureSimulated(long id, double speed, double x, double y, double z,
                                        double forwardX, double forwardZ, double slope, Body body) {
        double horizontalLength = Math.hypot(forwardX, forwardZ);
        if (Double.isFinite(speed) && speed >= 0 && horizontalLength > 0.001) {
            var key = new VehicleId(current.networkId, current.streamIndex, id);
            current.cars.put(key, new Sample(new Vec3(x, y, z), forwardX / horizontalLength,
                forwardZ / horizontalLength, slope, 0, body, speed));
        }
    }

    public static void end() {
        Frame frame = current;
        current = null;
        if (frame == null) {
            return;
        }
        var motion = new ArrayList<Vehicle>();
        Frame last = previous != null && previous.networkId == frame.networkId && previous.server == frame.server
            && previous.level == frame.level ? previous : null;
        frame.cars.forEach((key, car) -> {
            Sample before = last == null ? null : last.cars.get(key);
            double speed;
            Vec3 from;
            if (car.simulatedSpeed != null) {
                speed = car.simulatedSpeed;
                // Do not sweep across a jump after a missed render or a simulation reset.
                from = before != null && frame.tick - last.tick <= 4
                    && car.position.closerThan(before.position, 4 + speed * 0.2) ? before.position : car.position;
            } else {
                double elapsed = last == null ? 0 : frame.seconds - last.seconds;
                // A looping or reassigned slot must not sweep across its teleport.
                if (before == null || elapsed <= 0 || elapsed > 0.2
                    || Math.abs(car.routeTime - before.routeTime - elapsed) >= 0.0001) {
                    return;
                }
                from = before.position;
                speed = car.position.distanceTo(from) / elapsed;
            }
            if (speed >= 0.3 && Double.isFinite(speed)) {
                motion.add(new Vehicle(key, from, car.position, car.forwardX, car.forwardZ, car.slope, speed, car.body));
            }
        });
        TrafficPulseTraffic.publish(frame.server, motion);
        previous = frame;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    private static void clear() {
        if (previous != null || current != null) {
            current = null;
            previous = null;
            sampledNetwork = null;
            TrafficPulseTraffic.clear();
        }
    }

    static Body bodyOf(String vehicle) {
        // Rounded bounds from the 0.5.6 near models, including both pieces of a container truck.
        return switch (vehicle) {
            case "BUS" -> new Body(6.18, 1.66, 3.34, true);
            case "VAN" -> new Body(2.22, 1.39, 2.57, true);
            case "GOODS", "GOODS_BLUE", "GOODS_GREEN" -> new Body(3.10, 1.56, 3.28, true);
            case "TRUCK" -> new Body(3.63, 1.57, 3.20, true);
            case "CONTAINER", "CONTAINER_RED", "CONTAINER_YELLOW", "CONTAINER_GREEN",
                "CONTAINER_ROYAL_BLUE", "CONTAINER_ORANGE" -> new Body(8.16, 1.57, 4.15, true);
            case "RIPLEY" -> new Body(4.38, 1.76, 2.55, false);
            case "FORKLIFT" -> new Body(1.82, 0.63, 2.61, false);
            case "CIVIC" -> new Body(2.41, 1.20, 1.51, false);
            default -> new Body(2.55, 1.20, 1.54, false);
        };
    }

    private static final class Frame {
        final MinecraftServer server;
        final ClientLevel level;
        final long tick;
        final double cameraY;
        final Map<VehicleId, Sample> cars = new HashMap<>();
        long networkId;
        int streamIndex;
        double seconds;
        double routeTime;
        long seed;

        Frame(MinecraftServer server, ClientLevel level, long tick, double cameraY) {
            this.server = server;
            this.level = level;
            this.tick = tick;
            this.cameraY = cameraY;
        }
    }

    private record Sample(Vec3 position, double forwardX, double forwardZ, double slope, double routeTime, Body body,
                          Double simulatedSpeed) {}
}
