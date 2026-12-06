package functionhook.oldwu.client.traffic;

import functionhook.oldwu.Old_Wu_java;
import functionhook.oldwu.cat.traffic.TrafficPulseTraffic.Body;
import java.lang.reflect.Field;

/** Read the package-private 0.7.5 simulation without requiring TrafficPulse on the build classpath. */
public final class TrafficPulse075Access {
    private static Layout layout;
    private static boolean unavailable;

    private TrafficPulse075Access() {}

    public static void capture(Object car) {
        if (unavailable) {
            return;
        }
        try {
            if (layout == null) {
                layout = Layout.read(car.getClass());
            }
            Object pose = layout.pose.get(car);
            Object vehicle = layout.vehicle.get(car);
            Object custom = layout.custom.get(vehicle);
            String shape = ((Enum<?>) layout.shape.get(vehicle)).name();
            Body body = TrafficPulseCapture.bodyOf(switch (shape) {
                case "TRACTOR" -> "TRUCK";
                case "TRUCK" -> "GOODS";
                case "TRAILER" -> "CONTAINER";
                case "AIRPORT_TUG" -> "RIPLEY";
                case "CAR" -> "honda_civic".equals(layout.model.get(vehicle)) ? "CIVIC" : "CAR";
                default -> shape;
            });
            if (custom != null) {
                body = new Body(layout.length.getDouble(custom) / 2, layout.halfWidth.getDouble(custom),
                    layout.height.getDouble(custom), body.alwaysFlattens());
            }
            TrafficPulseCapture.captureSimulated(layout.id.getLong(car), layout.speed.getDouble(car),
                layout.x.getDouble(pose), layout.y.getDouble(pose), layout.z.getDouble(pose),
                layout.fx.getDouble(pose), layout.fz.getDouble(pose), layout.slope.getDouble(pose), body);
        } catch (ReflectiveOperationException | RuntimeException error) {
            unavailable = true;
            Old_Wu_java.LOGGER.warn("Could not read TrafficPulse 0.7.5 vehicle data", error);
        }
    }

    private record Layout(Field id, Field speed, Field pose, Field vehicle, Field x, Field y, Field z,
                          Field fx, Field fz, Field slope, Field shape, Field model, Field custom,
                          Field length, Field halfWidth, Field height) {
        static Layout read(Class<?> car) throws ReflectiveOperationException {
            Field pose = field(car, "render");
            Field vehicle = field(car, "vehicle");
            Class<?> p = pose.getType();
            Class<?> v = vehicle.getType();
            Field custom = field(v, "custom");
            Class<?> c = custom.getType();
            return new Layout(field(car, "id"), field(car, "speed"), pose, vehicle, field(p, "x"),
                field(p, "y"), field(p, "z"), field(p, "fx"), field(p, "fz"), field(p, "slope"),
                field(v, "shape"), field(v, "model"), custom, field(c, "length"), field(c, "halfWidth"),
                field(c, "height"));
        }

        private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }
    }
}
