package functionhook.oldwu.client.traffic;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.neoforged.fml.loading.moddiscovery.ModFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;

/** The bytecode contracts used by the optional TrafficPulse mixins. */
public record TrafficPulseHooks(boolean legacy, boolean simulated, boolean impacts) {
    private static final String PACKAGE = "heishan/traffic/";
    private static final String NETWORK = "L" + PACKAGE + "TrafficNetwork;";
    private static final String POINT = "L" + PACKAGE + "TrafficNetwork$Point;";
    private static final String CONTEXT = "L" + PACKAGE + "VehicleRenderContext;";
    private static final String LIGHT_POS = "Lnet/minecraft/core/BlockPos$MutableBlockPos;";
    private static final String VEHICLE = "L" + PACKAGE + "TrafficVehicle;";
    private static final String VEHICLE_ARGS = "DDDDDDDF" + VEHICLE + "Z";

    public static final String LEGACY_DRAW = "draw(" + CONTEXT + NETWORK + POINT + "DDDD)V";
    public static final String LEGACY_CAR = "(" + POINT + "D" + CONTEXT + LIGHT_POS + VEHICLE_ARGS + ")V";
    public static final String LEGACY_VEHICLES = "vehicles(D" + POINT + "DDL" + PACKAGE + "TrafficNetwork$Vehicles;)V";
    public static final String LEGACY_STREAM = "Ljava/util/Iterator;next()Ljava/lang/Object;";
    public static final String LEGACY_EMIT = "L" + PACKAGE + "TrafficNetwork$Vehicles;car(" + VEHICLE_ARGS + ")V";
    public static final int LEGACY_ROUTE_TIME = 39;
    public static final int LEGACY_SEED = 89;

    public static final String SIMULATED_DRAW = "draw(" + CONTEXT + NETWORK + POINT + "DDZ)V";
    public static final String SIMULATED_DRAW_WITH_PARKING = "draw(" + CONTEXT + NETWORK + POINT + "DDZZZ)V";
    private static final String LOD_VEHICLES = "L" + PACKAGE + "HelianVehicles;";
    public static final String SIMULATED_DRAW_WITH_LOD = "draw(" + CONTEXT + NETWORK + POINT
        + "DDZZZDLorg/joml/Matrix4f;" + LOD_VEHICLES + ")V";
    private static final String SIMULATED_CAR_TAIL =
        "Lcom/mojang/blaze3d/vertex/PoseStack;L" + PACKAGE + "TrafficSimulation$Car;D)V";
    private static final String SIMULATED_CAR_ARGS = POINT + "D" + CONTEXT + LIGHT_POS + SIMULATED_CAR_TAIL;
    public static final String SIMULATED_CAR = "(" + SIMULATED_CAR_ARGS;
    public static final String SIMULATED_CAR_WITH_PARKING = "(Z" + SIMULATED_CAR_ARGS;
    public static final String SIMULATED_CAR_WITH_LOD = "(Z" + POINT + "DD" + CONTEXT + LIGHT_POS
        + NETWORK + "D" + LOD_VEHICLES + SIMULATED_CAR_TAIL;
    public static final String FRUSTUM = CONTEXT + "frustum()Lnet/minecraft/client/renderer/culling/Frustum;";
    private static final String VISIT = NETWORK + "visit(" + POINT + "DL" + PACKAGE + "TrafficNetwork$Visitor;)V";

    public static final String APPLY_IMPACTS = "applyImpacts(Lnet/minecraft/server/level/ServerLevel;Ljava/util/List;)V";
    public static final String IMPACT_ENTITIES = "Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass"
        + "(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";

    static final TrafficPulseHooks NONE = new TrafficPulseHooks(false, false, false);

    // Read from the mod file before Mixin loads or transforms the optional classes.
    static TrafficPulseHooks detect(ModFile file) {
        try {
            ClassNode renderer = read(file, "WorldVehicleRenderer");
            boolean simulated = (hasSimulatedRenderer(renderer, SIMULATED_DRAW, SIMULATED_CAR)
                || hasSimulatedRenderer(renderer, SIMULATED_DRAW_WITH_PARKING, SIMULATED_CAR_WITH_PARKING)
                || hasSimulatedRenderer(renderer, SIMULATED_DRAW_WITH_LOD, SIMULATED_CAR_WITH_LOD))
                && hasSimulationFields(file);
            boolean legacy = !simulated && hasLegacyHooks(file, renderer);
            boolean impacts = (simulated || legacy)
                && !calls(method(read(file, "NearTraffic"), APPLY_IMPACTS), IMPACT_ENTITIES).isEmpty();
            return new TrafficPulseHooks(legacy, simulated, impacts);
        } catch (IOException | IllegalArgumentException error) {
            LogUtils.getLogger().warn("Could not inspect TrafficPulse hooks", error);
            return NONE;
        }
    }

    private static boolean hasSimulatedRenderer(ClassNode renderer, String drawSelector, String callbackDescriptor) {
        MethodNode draw = method(renderer, drawSelector);
        return !calls(draw, VISIT).isEmpty()
            && !calls(carCallback(renderer, draw, callbackDescriptor), FRUSTUM).isEmpty();
    }

    private static boolean hasLegacyHooks(ModFile file, ClassNode renderer) throws IOException {
        MethodNode draw = method(renderer, LEGACY_DRAW);
        if (calls(draw, NETWORK + LEGACY_VEHICLES).isEmpty() || carCallback(renderer, draw, LEGACY_CAR) == null
            || !isEnum(read(file, "TrafficVehicle"))) {
            return false;
        }
        ClassNode network = read(file, "TrafficNetwork");
        MethodNode vehicles = method(network, LEGACY_VEHICLES);
        List<MethodInsnNode> emit = calls(vehicles, LEGACY_EMIT);
        if (emit.isEmpty() || calls(vehicles, LEGACY_STREAM).size() != 1) {
            return false;
        }
        try {
            var frames = new Analyzer<>(new BasicInterpreter()).analyze(network.name, vehicles);
            for (MethodInsnNode call : emit) {
                var frame = frames[vehicles.instructions.indexOf(call)];
                if (frame == null || frame.getLocals() <= LEGACY_SEED
                    || !BasicValue.DOUBLE_VALUE.equals(frame.getLocal(LEGACY_ROUTE_TIME))
                    || !BasicValue.LONG_VALUE.equals(frame.getLocal(LEGACY_SEED))) {
                    return false;
                }
            }
            return true;
        } catch (AnalyzerException error) {
            LogUtils.getLogger().warn("Could not verify TrafficPulse legacy vehicle locals", error);
            return false;
        }
    }

    private static boolean hasSimulationFields(ModFile file) throws IOException {
        ClassNode car = read(file, "TrafficSimulation$Car");
        ClassNode vehicle = read(file, "TrafficVehicle");
        String pose = "TrafficPath$Pose";
        String custom = "CustomVehicles$Model";
        return fields(car, "J", "id") && fields(car, "D", "speed")
            && fields(car, VEHICLE, "vehicle") && fields(car, "L" + PACKAGE + pose + ";", "render")
            && fields(read(file, pose), "D", "x", "y", "z", "fx", "fz", "slope")
            && fields(vehicle, "Ljava/lang/String;", "model")
            && fields(vehicle, "L" + PACKAGE + "TrafficVehicle$Shape;", "shape")
            && isEnum(read(file, "TrafficVehicle$Shape"))
            && fields(vehicle, "L" + PACKAGE + custom + ";", "custom")
            && fields(read(file, custom), "D", "length", "halfWidth", "height");
    }

    private static ClassNode read(ModFile file, String name) throws IOException {
        var path = file.findResource("heishan", "traffic", name + ".class");
        if (!Files.isRegularFile(path)) {
            return null;
        }
        var node = new ClassNode();
        try (var stream = Files.newInputStream(path)) {
            new ClassReader(stream).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return node;
    }

    private static boolean fields(ClassNode node, String type, String... names) {
        return node != null && Arrays.stream(names).allMatch(name -> node.fields.stream()
            .anyMatch(field -> field.name.equals(name) && field.desc.equals(type)));
    }

    private static boolean isEnum(ClassNode node) {
        return node != null && (node.access & Opcodes.ACC_ENUM) != 0;
    }

    private static MethodNode method(ClassNode node, String selector) {
        return node == null ? null : node.methods.stream().filter(m -> (m.name + m.desc).equals(selector))
            .findFirst().orElse(null);
    }

    private static MethodNode carCallback(ClassNode renderer, MethodNode draw, String descriptor) {
        var matches = renderer.methods.stream().filter(m -> m.desc.equals(descriptor)).toList();
        if (matches.size() != 1 || (matches.getFirst().access & Opcodes.ACC_STATIC) != 0) {
            return null;
        }
        MethodNode callback = matches.getFirst();
        for (var instruction : draw.instructions) {
            if (instruction instanceof InvokeDynamicInsnNode dynamic) {
                for (Object argument : dynamic.bsmArgs) {
                    if (argument instanceof Handle handle && handle.getOwner().equals(renderer.name)
                        && handle.getName().equals(callback.name) && handle.getDesc().equals(descriptor)) {
                        return callback;
                    }
                }
            }
        }
        return null;
    }

    private static List<MethodInsnNode> calls(MethodNode method, String target) {
        var matching = new ArrayList<MethodInsnNode>();
        if (method != null) {
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call
                    && ("L" + call.owner + ";" + call.name + call.desc).equals(target)) {
                    matching.add(call);
                }
            }
        }
        return matching;
    }
}
