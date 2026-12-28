package io.github.waldas1981.universalhammer.ability;

/** A single ability implementation. All methods execute on the server main thread. */
public interface Ability {
    void execute(AbilityContext context);
}
