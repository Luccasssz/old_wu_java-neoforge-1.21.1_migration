package functionhook.oldwu.cat.traffic;

import functionhook.oldwu.cat.CatMatingLogic;
import functionhook.oldwu.cat.CatPartners;
import functionhook.oldwu.cat.CatState;
import functionhook.oldwu.cat.traffic.TrafficPulseTraffic.VehicleId;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.level.pathfinder.Path;

public final class TrafficChaseGoal extends Goal {
    private static final double SPRINT_SPEED = 1.33; // The vanilla cat's standing sprint speed modifier.
    private static final double CROSSING_SPEED = 7.0; // Estimated lateral sprint speed, in blocks per second.
    private final Cat cat;
    private Path path;
    private VehicleId vehicleId;
    private int lastSeenTick;
    private int readyAtTick;
    private double entryFraction;
    private boolean dashed;

    public TrafficChaseGoal(Cat cat) {
        this.cat = cat;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!canDash()) {
            vehicleId = null;
            return false;
        }
        var approach = TrafficPulseTraffic.findApproach(cat, vehicleId);
        if (approach == null) {
            if (cat.tickCount - lastSeenTick >= 4) {
                vehicleId = null;
            }
            return false;
        }
        lastSeenTick = cat.tickCount;
        if (vehicleId == null) {
            vehicleId = approach.vehicleId();
            readyAtTick = cat.tickCount + 4 + cat.getRandom().nextInt(8);
            entryFraction = 0.12 + 0.58 * cat.getRandom().nextDouble();
            dashed = false;
        }
        if (dashed || cat.tickCount < readyAtTick) {
            return false;
        }
        double gap = approach.distanceToSide() - cat.getBbWidth() / 2;
        double timeToReachLane = 0.10 + gap / CROSSING_SPEED;
        // Pick a moment between the front and the rear of this car. Keep the goal unclaimed while waiting.
        if (gap < 0.10 || approach.timeAt(entryFraction) > timeToReachLane
            || approach.untilRear() < timeToReachLane * 0.65) {
            return false;
        }
        path = cat.getNavigation().createPath(BlockPos.containing(approach.lane()), 0);
        return path != null && path.canReach();
    }

    @Override
    public boolean canContinueToUse() {
        return canDash() && path != null && !path.isDone() && cat.getNavigation().getPath() == path;
    }

    @Override
    public void start() {
        dashed = true;
        cat.getNavigation().moveTo(path, SPRINT_SPEED);
        path = cat.getNavigation().getPath();
    }

    @Override
    public void stop() {
        if (path != null && cat.getNavigation().getPath() == path) {
            cat.getNavigation().stop();
        }
        path = null;
    }

    private boolean canDash() {
        return !cat.isOrderedToSit() && !cat.isPassenger() && CatPartners.getState(cat) == CatState.COMMON
            && !CatMatingLogic.isMaodie(cat);
    }
}
