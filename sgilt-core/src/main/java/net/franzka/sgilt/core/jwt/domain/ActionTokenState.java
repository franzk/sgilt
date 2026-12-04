package net.franzka.sgilt.core.jwt.domain;

/**
 * État d'un {@link ActionToken} : en attente ({@code OPEN}), ou utilisé ({@code USED}) une fois
 * l'action qu'il protégeait menée à bien (création du compte).
 */
public enum ActionTokenState {
    OPEN,
    USED
}
