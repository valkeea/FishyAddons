package me.valkeea.fishyaddons.hud.base;

/**
 * Implementing elements are rendered in the container stratum and can respond to hover events.
 */
public interface ContainerElement {
    boolean isHovered(double mX, double mY);
}
