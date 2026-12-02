package botamochi129.bte.mod.packet;

import botamochi129.bte.mod.block.StraightNodeBlock;
import botamochi129.bte.mod.block.entity.StraightNodeBlockEntity;
import org.mtr.mapping.holder.*;
import org.mtr.mapping.registry.PacketHandler;
import org.mtr.mapping.tool.PacketBufferReceiver;
import org.mtr.mapping.tool.PacketBufferSender;
import org.mtr.mod.Init;

public class PacketUpdateStraightNodeAngle extends PacketHandler {
    private static final double UNBOUND_SENTINEL = -129129.0;

    private final BlockPos blockPos;
    private final double angle;
    // ★ 追加: オフセット値
    private final double offsetX;
    private final double offsetY;
    private final double offsetZ;

    public PacketUpdateStraightNodeAngle(PacketBufferReceiver receiver) {
        this.blockPos = BlockPos.fromLong(receiver.readLong());
        this.angle = receiver.readDouble();
        // ★ 追加: オフセット値の読み込み
        this.offsetX = receiver.readDouble();
        this.offsetY = receiver.readDouble();
        this.offsetZ = receiver.readDouble();
    }

    public PacketUpdateStraightNodeAngle(BlockPos blockPos, double angle, double offsetX, double offsetY, double offsetZ) {
        this.blockPos = blockPos;
        this.angle = angle;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
    }

    @Override
    public void write(PacketBufferSender packetBufferSender) {
        packetBufferSender.writeLong(blockPos.asLong());
        packetBufferSender.writeDouble(angle);
        // ★ 追加: オフセット値の書き込み
        packetBufferSender.writeDouble(offsetX);
        packetBufferSender.writeDouble(offsetY);
        packetBufferSender.writeDouble(offsetZ);
    }

    @Override
    public void runServer(MinecraftServer minecraftServer, ServerPlayerEntity serverPlayerEntity) {
        if (minecraftServer == null) return;

        minecraftServer.execute(() -> {
            World world = serverPlayerEntity.getEntityWorld();
            if (world == null || !Init.isChunkLoaded(world, blockPos)) return;
            if (!hasEditPermission(serverPlayerEntity)) return;
            if (!isWithinEditDistance(serverPlayerEntity, blockPos)) return;

            BlockState state = world.getBlockState(blockPos);
            if (!(state.getBlock().data instanceof StraightNodeBlock)) return;

            org.mtr.mapping.holder.BlockEntity rawBe = world.getBlockEntity(blockPos);
            if (rawBe == null || !(rawBe.data instanceof StraightNodeBlockEntity be)) return;

            boolean needsUpdate = false;

            // 1. 角度の適用
            if (angle <= UNBOUND_SENTINEL + 1.0D) {
                if (be.isBound()) {
                    be.unbind();
                    needsUpdate = true;
                }
            } else if (Double.isFinite(angle)) {
                if (!be.isBound() || Math.abs(be.getAngleDegrees() - angle) > 0.001) {
                    be.bind(angle);
                    needsUpdate = true;
                }
            }

            // 2. オフセットの適用
            // ※ StraightNodeBlockEntity に getOffsetX/Y/Z, setOffset メソッドが必要です
            if (Double.isFinite(offsetX) && Double.isFinite(offsetY) && Double.isFinite(offsetZ)
                    && (Math.abs(be.getOffsetX() - offsetX) > 0.001
                    || Math.abs(be.getOffsetY() - offsetY) > 0.001
                    || Math.abs(be.getOffsetZ() - offsetZ) > 0.001)) {

                be.setOffset(offsetX, offsetY, offsetZ);
                needsUpdate = true;
            }

            // 3. 変更があればレールデータを更新
            if (needsUpdate) {
                // bind() 内で既に呼ばれている可能性もあるが、
                // オフセット変更時にも確実にレールを再生成させるため明示的に呼び出す
                be.updateConnectedRails(true);
                be.markDirty2();
            }
        });
    }


    private static boolean hasEditPermission(ServerPlayerEntity serverPlayerEntity) {
        try {
            return serverPlayerEntity.hasPermissionLevel(2);
        } catch (Throwable ignored) {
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
}
