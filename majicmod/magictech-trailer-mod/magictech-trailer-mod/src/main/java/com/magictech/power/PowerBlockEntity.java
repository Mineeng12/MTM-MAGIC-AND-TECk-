package com.magictech.power;

/**
 * Anything that holds Energy and sits on the power grid: generators, machines, energy cubes.
 * Energy lives in a plain buffer. The grid moves it, and a wire only carries as much per tick as its tier allows.
 */
public interface PowerBlockEntity {
    int energy();

    int capacity();

    /** True if the grid may take energy out of this block (generators and energy cubes). */
    boolean canSupply();

    /** True if the grid may put energy into this block (machines and energy cubes). */
    boolean canAccept();

    /** Removes up to {@code max} energy from the buffer and returns how much was removed. */
    int extract(int max);

    /** Adds up to {@code max} energy to the buffer and returns how much was added. */
    int insert(int max);
}
