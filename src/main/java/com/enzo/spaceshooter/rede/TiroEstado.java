package com.enzo.spaceshooter.rede;

import java.io.Serializable;

public class TiroEstado implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int id;
    private int x;
    private int y;
    private final int playerId;

    public TiroEstado(int id, int x, int y, int playerId) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.playerId = playerId;
    }

    public int getId() {
        return id;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getPlayerId() {
        return playerId;
    }

    public void setX(int x) {
        this.x = x;
    }
}
