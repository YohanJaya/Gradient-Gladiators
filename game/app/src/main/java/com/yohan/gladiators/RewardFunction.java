package com.yohan.gladiators;

public interface RewardFunction {
    float compute(Character brute, Character knight);
    boolean isDone(Character brute, Character knight);
    void reset();
}