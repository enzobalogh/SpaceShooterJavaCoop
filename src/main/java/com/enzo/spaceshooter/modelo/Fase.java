
package com.enzo.spaceshooter.modelo;

import com.enzo.spaceshooter.audio.AudioManager;
import com.enzo.spaceshooter.rede.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import javax.swing.JPanel;
import java.rmi.RemoteException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class Fase extends JPanel implements ActionListener {


    private Image fundo;
    private Player player;

    private Timer timer;
    private boolean emJogo;
    private boolean jogoGanho;

    private boolean jogoPausado;
    private AudioManager audioManager;
    private boolean audioFinalTocado;
    private int xFundo = 0;
    private int velocidadeFundo = 2;

    private IGameSession sessao;
    private int playerId;

    private Player outroPlayer;
    private volatile GameStateSnapshot estadoAtual;

    private ScheduledExecutorService comunicacao;
    private AtomicReference<PlayerInputData> inputPendente;

    private Map<Integer, Inimigo1> inimigosVisuais = new HashMap<>();
    private Map<Integer, Tiro> tirosVisuais = new HashMap<>();
    private boolean escPressionado;


    public Fase(IGameSession sessao, int playerId) {
        this.sessao = sessao;
        this.playerId = playerId;
        setFocusable(true);
        setDoubleBuffered(true);
        fundo = carregarImagem("/componentes-graficos/Backgrounds/fundopreto.png");

        player = new Player();
        player.load(playerId);

        outroPlayer = new Player();
        outroPlayer.load(playerId == 1 ? 2 : 1);

// Comando inicial: nenhuma tecla pressionada
        inputPendente = new AtomicReference<>(
                new PlayerInputData(0, 0, false) //player começa parado e sem atirar
        );

        comunicacao = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "Comunicacao-RMI");
            thread.setDaemon(true);
            return thread;
        });

        comunicacao.scheduleAtFixedRate(() -> {
            try {
                sessao.sendInput(playerId, inputPendente.get());
                estadoAtual = sessao.getGameState();

            } catch (RemoteException ex) {
                System.err.println("[RMI] Erro ao atualizar estado: " + ex.getMessage());
            }
        }, 0, 33, TimeUnit.MILLISECONDS);
        //scheduleAtFixedRate() é um
        // método que envia atualizações, como o id do player e o último estado do PlayerInputData,
        //  entre threads em um determinado intervalo de tempo
        // (no nosso caso a cada 33 ms)

        audioManager = new AudioManager();

        addKeyListener(new TecladoAdapter());

        timer = new Timer(5, this);

        emJogo = true;
        jogoGanho = false;
        audioFinalTocado = false;

        audioManager.reproduzir();
        timer.start();
    }

    private void sincronizarInimigos() {
        if (estadoAtual == null) {
            return;
        }

        // IDs dos inimigos que continuam ativos no servidor.
        java.util.Set<Integer> idsAtivos = new java.util.HashSet<>();

        for (InimigoEstado estado : estadoAtual.getInimigos()) {
            int id = estado.getId();
            idsAtivos.add(id);

            // Cria a imagem somente se o ID ainda não estiver no mapa.
            if (!inimigosVisuais.containsKey(id)) {
                Inimigo1 inimigo = new Inimigo1(
                        estado.getX(),
                        estado.getY()
                );

                inimigo.load();
                inimigosVisuais.put(id, inimigo);
            }
        }

        // Remove imagens de inimigos que já não existem no servidor.
        inimigosVisuais.keySet().retainAll(idsAtivos);
    }

    private void sincronizarTiros() {
        if (estadoAtual == null) {
            return;
        }

        java.util.Set<Integer> idsAtivos = new java.util.HashSet<>();

        for (TiroEstado estado : estadoAtual.getTiros()) {
            int id = estado.getId();
            idsAtivos.add(id);

            if (!tirosVisuais.containsKey(id)) {
                Tiro tiro = new Tiro(estado.getX(), estado.getY());
                tiro.load();
                tirosVisuais.put(id, tiro);
            }
        }

        tirosVisuais.keySet().retainAll(idsAtivos);
    }

    public void desenhaVidas(Graphics graficos) {
        PlayerEstado estadoLocal = getEstadoLocal();

        if (estadoLocal == null) {
            return;
        }

        int vidas = estadoLocal.getVidas();
        for (int i = 0; i < vidas; i++) {
            int x = 1100 + (i * 35);
            int y = 20;

            graficos.drawImage(player.getImagem(), x, y, 25, 25, this);
        }

    }

    private void desenhaScore(Graphics2D graficos) {
        graficos.setColor(Color.WHITE);
        graficos.setFont(new Font("Arial", Font.BOLD, 28));
        graficos.drawString("Score: " + estadoAtual.getPontuacaoCompartilhada(), 20, 40);
    }

    private PlayerEstado getEstadoLocal() {
        if (estadoAtual == null) {
            return null;
        }

        return playerId == 1
                ? estadoAtual.getPlayer1()
                : estadoAtual.getPlayer2();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D graficos = (Graphics2D) g.create();
        if (emJogo) {
            // Desenha o fundo
            graficos.drawImage(fundo, xFundo, 0, getWidth(), getHeight(), this);
            // Desenha cópia do fundo
            graficos.drawImage(fundo, xFundo + getWidth(), 0, getWidth(), getHeight(), this);

            if (estadoAtual != null) {

                PlayerEstado estadoPlayer1 = estadoAtual.getPlayer1();
                PlayerEstado estadoPlayer2 = estadoAtual.getPlayer2();

                if (playerId == 1) {
                    desenhaPlayer(graficos, player, estadoPlayer1);
                    desenhaPlayer(graficos, outroPlayer, estadoPlayer2);
                } else {
                    desenhaPlayer(graficos, player, estadoPlayer2);
                    desenhaPlayer(graficos, outroPlayer, estadoPlayer1);
                }

                // Desenha as vidas do jogador local
                desenhaVidas(graficos);

                // Desenha os tiros enviados pelo servidor
                sincronizarTiros();

                for (TiroEstado estado : estadoAtual.getTiros()) {
                    Tiro visual = tirosVisuais.get(estado.getId());

                    if (visual == null || visual.getImagem() == null) {
                        continue;
                    }

                    Graphics2D gTiro = (Graphics2D) graficos.create();

                    gTiro.rotate(
                            Math.toRadians(90),
                            estado.getX() + visual.getImagem().getWidth(null) / 2.0,
                            estado.getY() + visual.getImagem().getHeight(null) / 2.0);

                    gTiro.drawImage(
                            visual.getImagem(),
                            estado.getX(),
                            estado.getY(),
                            this);

                    gTiro.dispose();
                }

                sincronizarInimigos();

                for (InimigoEstado inimigo : estadoAtual.getInimigos()) {
                    Inimigo1 visual = inimigosVisuais.get(inimigo.getId());

                    if (visual != null) {
                        desenhaInimigo1(graficos, visual, inimigo);
                    }
                }

                // Desenha o score compartilhado por cima dos elementos do jogo
                desenhaScore(graficos);
            }

            if (jogoGanho) {
                Image triunfo = carregarImagem("/componentes-graficos/Backgrounds/jogoGanho.jpg");
                graficos.drawImage(triunfo, 0, 0, getWidth(), getHeight(), this);

            }
        } else {
            Image fimJogo = carregarImagem("/componentes-graficos/Backgrounds/fimdejogo.jpg");
            graficos.drawImage(fimJogo, 0, 0, getWidth(), getHeight(), this);

        }

        graficos.dispose();
    }

    private void desenhaPlayer(Graphics2D graficos, Player player, PlayerEstado estado) {
        if (estado == null || estado.getVidas() <= 0 ||
                player.getImagem() == null) {
            return;
        }

        Graphics2D gPlayer = (Graphics2D) graficos.create();

        gPlayer.rotate(
                Math.toRadians(90),
                estado.getX() + player.getImagem().getWidth(null) / 2.0,
                estado.getY() + player.getImagem().getHeight(null) / 2.0
        );

        gPlayer.drawImage(
                player.getImagem(),
                estado.getX(),
                estado.getY(),
                this
        );

        gPlayer.dispose();
    }

    private void desenhaInimigo1(Graphics2D graficos, Inimigo1 inimigo1, InimigoEstado estado) {
        if (estado == null || inimigo1.getImagem() == null) {
            return;
        }

        Graphics2D gInimigo = (Graphics2D) graficos.create();

        gInimigo.rotate(
                Math.toRadians(90),
                estado.getX() + inimigo1.getImagem().getWidth(null) / 2.0,
                estado.getY() + inimigo1.getImagem().getHeight(null) / 2.0
        );

        gInimigo.drawImage(
                inimigo1.getImagem(),
                estado.getX(),
                estado.getY(),
                this
        );

        gInimigo.dispose();
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        atualizarFlagsStatus();

        if (!emJogo || jogoPausado || jogoGanho) {
            repaint();
            return;
        }

        xFundo -= velocidadeFundo;
        if (xFundo <= -getWidth()) {
            xFundo = 0;
        }

        repaint();
    }

    private void atualizarFlagsStatus() {
        if (estadoAtual == null) {
            return;
        }

        StatusPartida status = estadoAtual.getStatusPartida();

        switch (status) {
            case EM_ANDAMENTO:
                emJogo = true;
                jogoPausado = false;
                jogoGanho = false;
                break;
            case PAUSADA:
                emJogo = true;
                jogoPausado = true;
                break;
            case VITORIA:
                emJogo = true;
                jogoPausado = false;
                jogoGanho = true;
                tocarAudioFinal(true);
                break;
            case DERROTA:
                emJogo = false;
                jogoPausado = false;
                jogoGanho = false;
                tocarAudioFinal(false);
                break;
            default:
                emJogo = false;
                jogoPausado = false;
                jogoGanho = false;
                break;
        }
    }

    private void tocarAudioFinal(boolean vitoria) {
        if (audioFinalTocado) {
            return;
        }

        audioFinalTocado = true;
        audioManager.parar();

        if (vitoria) {
            audioManager.audioTriunfo();
        } else {
            audioManager.audioDerrota();
        }
    }

    private void solicitarPausa() {
        try {
            sessao.togglePause(playerId);
        } catch (RemoteException ex) {
            System.err.println("[RMI] Erro ao alternar pausa: " + ex.getMessage());
        }
    }

    private void atualizarInputPendente() {
        inputPendente.set(new PlayerInputData(
                player.getDx(),
                player.getDy(),
                player.isAtirando()
        ));
    }

    private Image carregarImagem(String caminho) {
        java.net.URL recurso = getClass().getResource(caminho);

        if (recurso == null) {
            System.err.println("Imagem não encontrada: " + caminho);
            return null;
        }

        return new ImageIcon(recurso).getImage();
    }

    private class TecladoAdapter extends KeyAdapter {
        @Override
        public void keyPressed(KeyEvent e) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                if (!escPressionado) {
                    escPressionado = true;
                    solicitarPausa();
                }
                return;
            }

            if (!jogoPausado) {
                player.keyPressed(e);
                atualizarInputPendente();
            }
        }

        @Override
        public void keyReleased(KeyEvent e) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                escPressionado = false;
                return;
            }

            player.keyRelease(e);
            atualizarInputPendente();
        }
    }

    public void setJogoPausado(boolean jogoPausado) {
        this.jogoPausado = jogoPausado;
    }
}
