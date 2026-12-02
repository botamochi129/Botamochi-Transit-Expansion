package botamochi129.bte.mod.packet;

import botamochi129.bte.mapping.LoaderImpl;
import botamochi129.bte.mod.data.ManualPowerLevelAccess;
import botamochi129.bte.mod.data.ManualReverserAccess;
import org.mtr.core.data.Data;
import org.mtr.core.data.Siding;
import org.mtr.core.data.VehicleExtraData;
import org.mtr.core.data.VehicleRidingEntity;
import org.mtr.core.simulation.Simulator;
import org.mtr.mapping.holder.MinecraftServer;
import org.mtr.mapping.holder.ServerPlayerEntity;
import org.mtr.mapping.holder.World;
import org.mtr.mapping.registry.PacketHandler;
import org.mtr.mapping.tool.PacketBufferReceiver;
import org.mtr.mapping.tool.PacketBufferSender;

import java.util.UUID;

/** Sets a reverser position after validating the sender as the active manual driver. */
public final class PacketSetManualReverser extends PacketHandler {
    private final int position;

    public PacketSetManualReverser(PacketBufferReceiver receiver) {
        position = receiver.readInt();
    }

    public PacketSetManualReverser(int position) {
        this.position = position;
    }

    @Override
    public void write(PacketBufferSender sender) {
        sender.writeInt(position);
    }

    @Override
    public void runServer(MinecraftServer minecraftServer, ServerPlayerEntity serverPlayerEntity) {
        if (minecraftServer == null || serverPlayerEntity == null || position < ManualReverserAccess.BTE_REVERSER_CUT || position > ManualReverserAccess.BTE_REVERSER_REVERSE) return;

        minecraftServer.execute(() -> {
            World world = serverPlayerEntity.getEntityWorld();
            Data data = world == null ? null : LoaderImpl.getDataForWorld(world);
            if (!(data instanceof Simulator simulator)) return;

            UUID playerId = serverPlayerEntity.getUuid();
            simulator.run(() -> {
                for (Siding siding : simulator.sidings) {
                    siding.iterateVehiclesAndRidingEntities((vehicleData, ridingEntity) -> {
                        if (!playerId.equals(ridingEntity.uuid) || !ridingEntity.isDriver()) return;
                        applyPosition(vehicleData, position);
                    });
                }
            });
        });
    }

    private static void applyPosition(VehicleExtraData vehicleData, int requestedPosition) {
        if (vehicleData == null || !vehicleData.getIsManualAllowed() || !vehicleData.getIsCurrentlyManual()) return;
        // MTR 4.0.5 represents both handles in one signed notch: -1 through -8 are B1..EB.
        if (vehicleData.getPowerLevel() >= 0) return;
        ManualReverserAccess state = (ManualReverserAccess) (Object) vehicleData;
        if (state.bte$getReverserPosition() == requestedPosition) return;
        state.bte$setReverserPosition(requestedPosition);
        if (requestedPosition == ManualReverserAccess.BTE_REVERSER_CUT) {
            ((ManualPowerLevelAccess) (Object) vehicleData).bte$setPowerLevel(-8);
        }
    }
}
