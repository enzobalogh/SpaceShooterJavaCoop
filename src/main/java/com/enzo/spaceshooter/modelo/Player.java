
package com.enzo.spaceshooter.modelo;

import com.enzo.spaceshooter.rede.ClienteRMI;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

public class Player {

    private int x, y;
    private Image imagem;
    private int altura, largura;
    private boolean isVisivel;
    private int vidaPLayer;

    // Estados das teclas pressionadas
    private boolean cima;
    private boolean baixo;
    private boolean esquerda;
    private boolean direita;
    private boolean atirando;

    private List<Tiro> tiros;

    public Player() {
        isVisivel = true;
        this.vidaPLayer = 3;

        tiros = new ArrayList<>();
    }

    public void load(int playerId) {
        if(playerId == 1){
        imagem = carregarImagem("/componentes-graficos/PNG/playerShip1_blue.png");
        } else {
            imagem = carregarImagem("/componentes-graficos/PNG/playerShip1_red.png");

        }
        altura = imagem.getHeight(null);
        largura = imagem.getWidth(null);
    }

    public Rectangle getBounds() {
        return new Rectangle(x, y, largura, altura);
    }

    private Image carregarImagem(String caminho) {
        java.net.URL recurso = getClass().getResource(caminho);

        if (recurso == null) {
            System.err.println("Imagem não encontrada: " + caminho);
            return null;
        }

        return new ImageIcon(recurso).getImage();
    }

    public void keyPressed(KeyEvent tecla) {
        int codigo = tecla.getKeyCode();

        if (codigo == KeyEvent.VK_A) {
            atirando = true;
        }
        if (codigo == KeyEvent.VK_UP) {
            cima = true;
        }
        if (codigo == KeyEvent.VK_DOWN) {
            baixo = true;
        }
        if (codigo == KeyEvent.VK_LEFT) {
            esquerda = true;
        }
        if (codigo == KeyEvent.VK_RIGHT) {
            direita = true;
        }
    }

    public void keyRelease(KeyEvent tecla) {
        int codigo = tecla.getKeyCode();

        if (codigo == KeyEvent.VK_A) {
            atirando = false;
        }
        if (codigo == KeyEvent.VK_UP) {
            cima = false;
        }
        if (codigo == KeyEvent.VK_DOWN) {
            baixo = false;
        }
        if (codigo == KeyEvent.VK_LEFT) {
            esquerda = false;
        }
        if (codigo == KeyEvent.VK_RIGHT) {
            direita = false;
        }
    }

    // Disponibiliza os comandos para envio ao servidor
    public int getDx() {
        return (direita ? 1 : 0) - (esquerda ? 1 : 0);
    }

    public int getDy() {
        return (baixo ? 1 : 0) - (cima ? 1 : 0);
    }

    public boolean isAtirando() {
        return atirando;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public Image getImagem() {
        return imagem;
    }

    public List<Tiro> getTiros() {
        return tiros;
    }

    public boolean isVisivel() {
        return isVisivel;
    }

    public void setVisivel(boolean visivel) {
        isVisivel = visivel;
    }

    public void perderVida() {
        if (vidaPLayer > 0) {
            vidaPLayer--;
        }
    }

    public int getVidaPlayer() {
        return vidaPLayer;
    }
}
