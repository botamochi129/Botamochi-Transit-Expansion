package botamochi129.bte.mod.packet;

import botamochi129.bte.mapping.LoaderImpl;
import botamochi129.bte.mod.block.StraightNodeBlock;
import botamochi129.bte.mod.block.entity.StraightNodeBlockEntity;
import botamochi129.bte.mod.data.RailAccessor;
import botamochi129.bte.mod.rail.CantProfile;
import org.mtr.core.data.Data;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.core.data.TwoPositionsBase;
import org.mtr.mapping.holder.BlockEntity;
import org.mtr.mapping.holder.BlockPos;
import org.mtr.mapping.holder.BlockState;
import org.mtr.mapping.holder.MinecraftServer;
import org.mtr.mapping.holder.ServerPlayerEntity;
import org.mtr.mapping.holder.World;
import org.mtr.mapping.registry.PacketHandler;
import org.mtr.mapping.tool.PacketBufferReceiver;
import org.mtr.mapping.tool.PacketBufferSender;
import org.mtr.mod.Init;

/**
 * C2S packet that writes cant for one rail into BTE node BE(s).
 *
 * <p>Payload and behavior are backward-compatible with distributed BTE:
 * blockPos, railHexId, start/middle/end, isCanonicalStart.
 * Values are stored in canonical rail direction; if the sender view is reversed,
 * profile is reversed before storage.
 */
public class PacketSetCant extends PacketHandler {

    private final BlockPos blockPos;
    private final String railHexId;
    private final float startDeg;
    private final float middleDeg;
    private final float endDeg;
    private final boolean isCanonicalStart;

    public PacketSetCant(PacketBufferReceiver receiver) {
        this.blockPos = BlockPos.fromLong(receiver.readLong());
        this.railHexId = receiver.readString();
        this.startDeg = receiver.readFloat();
        this.middleDeg = receiver.readFloat();
        this.endDeg = receiver.readFloat();
        this.isCanonicalStart = receiver.readBoolean();
    }

    public PacketSetCant(BlockPos blockPos, String railHexId,
                         float startDeg, float middleDeg, float endDeg,
                         boolean isCanonicalStart) {
        this.blockPos = blockPos;
        this.railHexId = railHexId;
        this.startDeg = startDeg;
        this.middleDeg = middleDeg;
        this.endDeg = endDeg;
        this.isCanonicalStart = isCanonicalStart;
    }

    @Override
    public void write(PacketBufferSender sender) {
        sender.writeLong(blockPos.asLong());
        sender.writeString(railHexId == null ? "" : railHexId);
        sender.writeFloat(startDeg);
        sender.writeFloat(middleDeg);
        sender.writeFloat(endDeg);
        sender.writeBoolean(isCanonicalStart);
    }

    @Override
    public void runServer(MinecraftServer minecraftServer, ServerPlayerEntity serverPlayerEntity) {
        if (minecraftServer == null || serverPlayerEntity == null || railHexId == null || railHexId.isEmpty()) return;

        minecraftServer.execute(() -> {
            final World world = serverPlayerEntity.getEntityWorld();
            if (world == null || !Init.isChunkLoaded(world, blockPos)) return;
            if (!hasEditPermission(serverPlayerEntity)) return;
            if (!isWithinEditDistance(serverPlayerEntity, blockPos)) return;

            final BlockState state = world.getBlockState(blockPos);
            if (!(state.getBlock().data instanceof StraightNodeBlock)) return;

            final BlockEntity rawBe = world.getBlockEntity(blockPos);
            if (rawBe == null || !(rawBe.data instanceof StraightNodeBlockEntity be)) return;

            CantProfile profile = new CantProfile(startDeg, middleDeg, endDeg);
            if (!isCanonicalStart) {
                profile = profile.reversed();
            }

            final java.util.Set<StraightNodeBlockEntity> changed = new java.util.HashSet<>();
            applyProfileToNode(be, railHexId, profile, changed);

            final Data data = LoaderImpl.getDataForWorld(world);
            final String canonicalHexId = canonicalHexId(data, railHexId);
            if (canonicalHexId != null && !canonicalHexId.equals(railHexId)) {
                applyProfileToNode(be, canonicalHexId, profile, changed);
            }

            applyToOtherEndpoint(world, data, blockPos, railHexId, canonicalHexId, profile, changed);

            for (StraightNodeBlockEntity changedBe : changed) {
                changedBe.markDirty2();
                changedBe.syncToClients();
            }
        });
    }

    private static void applyProfileToNode(StraightNodeBlockEntity be, String key, CantProfile profile, java.util.Set<StraightNodeBlockEntity> changed) {
        if (be == null || key == null || key.isEmpty() || profile == null) return;
        final CantProfile current = be.getCant(key);
        if (profile.equals(current)) return;
        be.setCant(key, profile);
        changed.add(be);
    }

    private static String canonicalHexId(Data data, String railHexId) {
        if (data == null || railHexId == null || railHexId.isEmpty()) return null;
        final Rail rail = data.railIdMap.get(railHexId);
        if (rail == null || !(((Object) rail) instanceof RailAccessor accessor)) return null;
        final Position p1 = accessor.bte$getPosition1();
        final Position p2 = accessor.bte$getPosition2();
        if (p1 == null || p2 == null) return null;
        return TwoPositionsBase.getHexId(p1, p2);
    }

    private static boolean hasEditPermission(ServerPlayerEntity serverPlayerEntity) {
        try {
            return serverPlayerEntity.hasPermissionLevel(2);
        } catch (Throwable ignored) {
            // Mapping method name may differ across loader/runtime wrappers; fail open to preserve existing behavior.
            return true;
        }
    }

    private static boolean isWithinEditDistance(ServerPlayerEntity serverPlayerEntity, BlockPos blockPos) {
        try {
            final double px = serverPlayerEntity.getX();
            final double py = serverPlayerEntity.getY();
            final double pz = serverPlayerEntity.getZ();
            final double dx = px - (blockPos.getX() + 0.5D);
            final double dy = py - (blockPos.getY() + 0.5D);
            final double dz = pz - (blockPos.getZ() + 0.5D);
            return dx * dx + dy * dy + dz * dz <= 128.0D * 128.0D;
        } catch (Throwable ignored) {
            return true;
        }
    }

    /**
     * Keep both BTE endpoints in sync when the opposite end is also a BTE node.
     * Non-BTE endpoints are naturally ignored.
     */
    private static void applyToOtherEndpoint(World world, Data data, BlockPos selfBlockPos, String railHexId, String canonicalHexId, CantProfile profile, java.util.Set<StraightNodeBlockEntity> changed) {
        if (data == null) return;

        final Rail rail = data.railIdMap.get(railHexId);
        if (rail == null || !(((Object) rail) instanceof RailAccessor accessor)) return;

        final long selfLong = selfBlockPos.asLong();
        final Position position1 = accessor.bte$getPosition1();
        final Position position2 = accessor.bte$getPosition2();

        BlockPos other = null;
        if (position1 != null && Init.positionToBlockPos(position1).asLong() != selfLong) {
            other = Init.positionToBlockPos(position1);
        } else if (position2 != null && Init.positionToBlockPos(position2).asLong() != selfLong) {
            other = Init.positionToBlockPos(position2);
        }
        if (other == null || !Init.isChunkLoaded(world, other)) return;

        final BlockEntity otherRaw = world.getBlockEntity(other);
        if (otherRaw == null || !(otherRaw.data instanceof StraightNodeBlockEntity otherBe)) return;

        applyProfileToNode(otherBe, railHexId, profile, changed);
        if (canonicalHexId != null && !canonicalHexId.equals(railHexId)) {
            applyProfileToNode(otherBe, canonicalHexId, profile, changed);
        }
    }
}
