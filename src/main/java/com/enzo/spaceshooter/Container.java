package com.enzo.spaceshooter;

import com.enzo.spaceshooter.modelo.Fase;
import com.enzo.spaceshooter.rede.IGameSession;

import javax.swing.*;

public class Container extends JFrame {
    public Container(IGameSession sessao, int playerId) {
        add(new Fase(sessao, playerId));
        setTitle("Space Shooter v.1");
        setSize(1920, 1080);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        this.setResizable(true);
        setVisible(true);
    }


}
