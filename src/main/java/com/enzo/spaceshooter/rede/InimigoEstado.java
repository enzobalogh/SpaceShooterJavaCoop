
package com.enzo.spaceshooter.rede;

import java.io.Serializable;

public class InimigoEstado implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;
    private int x;
    private int y;

    public InimigoEstado(int id, int x, int y) {
        this.id = id;
        this.x = x;
        this.y = y;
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
    public void setX(int x) {
        this.x = x;
    }
}
