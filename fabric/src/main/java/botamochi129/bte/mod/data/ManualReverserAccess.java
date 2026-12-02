package botamochi129.bte.mod.data;

public interface ManualReverserAccess {
    int BTE_REVERSER_CUT = 0;
    int BTE_REVERSER_NEUTRAL = 1;
    int BTE_REVERSER_FORWARD = 2;
    int BTE_REVERSER_REVERSE = 3;

    int bte$getReverserPosition();

    void bte$setReverserPosition(int position);

    int bte$getMotionDirection();

    void bte$setMotionDirection(int direction);
}
