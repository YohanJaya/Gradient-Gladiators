package com.yohan.gladiators;

/** Builds bare characters for tests: no model, no brain, no window. */
final class Fighters {

    static Character fighter(float health) {
        return new Character("fighter", 5f, new Health(health)) { };
    }

    /** A fighter standing at (x, 0, z). A new fighter faces -Z. */
    static Character fighterAt(float x, float z) {
        Character fighter = fighter(100);
        fighter.getNode().setLocalTranslation(x, 0, z);
        return fighter;
    }
}
