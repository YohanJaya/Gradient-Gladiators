package com.yohan.gladiators;

/**
 * A Brain that doesn't decide anything on its own — it just repeats whatever
 * action the RLBridge last wrote into it.
 *
 * Flow each game step:
 *   1. RLBridge reads a STEP line from Python
 *   2. RLBridge calls brain.setAction(parsedAction)
 *   3. Character.update() calls brain.decide(...)  -> returns the stored action
 *
 * (Proxy pattern: this brain is a stand-in for the real Python brain.)
 */
public class RemoteTrainingBrain implements Brain {


    private Action current = Action.idle();

    public void setAction(Action a) {
        this.current = (a != null) ? a : Action.idle();
    }

    @Override
    public Action decide(Character character, float tpf) {
        return current;
    }
}
