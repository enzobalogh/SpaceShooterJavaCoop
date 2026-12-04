
package com.enzo.spaceshooter.rede;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class GameSessionImpl extends UnicastRemoteObject implements IGameSession {

    private static final long serialVersionUID = 1L;

    private static final int MAX_JOGADORES = 2;
    private static final int VELOCIDADE_PLAYER = 5;

    private static final int PLAYER_LARGURA = 99;
    private static final int PLAYER_ALTURA = 75;
    private static final int INIMIGO_LARGURA = 93;
    private static final int INIMIGO_ALTURA = 84;
    private static final int TIRO_LARGURA = 9;
    private static final int TIRO_ALTURA = 54;
    private static final int VELOCIDADE_TIRO = 3;
    private static final int TIRO_LIMITE_X = 1350;
    private static final int INTERVALO_TIRO = 200;

    private final Map<Integer, PlayerData> jogadores = new HashMap<>();
    private final Map<Integer, String> nomes = new HashMap<>();

    private final List<InimigoEstado> inimigos = new ArrayList<>();
    private final AtomicInteger proximoIdInimigo = new AtomicInteger(1);

    private final List<TiroEstado> tiros = new ArrayList<>();
    private final AtomicInteger proximoIdTiro = new AtomicInteger(1);

    private StatusPartida statusPartida = StatusPartida.AGUARDANDO_JOGADORES;

    private int pontuacaoCompartilhada = 0;

    private static final int INTERVALO_GERACAO_INIMIGO = 2000;
    private static final int VELOCIDADE_INIMIGO = 5;
    private static final int PONTUACAO_VITORIA = 30;

    private long ultimoInimigoGerado = 0;

    private final ScheduledExecutorService gameLoop =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "GameSession-Loop");
                thread.setDaemon(true);
                return thread;
            });

    public GameSessionImpl() throws RemoteException {
        super();

        // Atualiza o estado dos jogadores a cada 16 ms.
        gameLoop.scheduleAtFixedRate(
                this::atualizarPartida,
                0,
                16,
                TimeUnit.MILLISECONDS
        );
    }

    private synchronized void adicionarInimigo(int x, int y) {

        int id = proximoIdInimigo.getAndIncrement();

        inimigos.add(new InimigoEstado(id, x, y));
    }

    private void gerarInimigos() {

        long agora = System.currentTimeMillis();

        if (agora - ultimoInimigoGerado >= INTERVALO_GERACAO_INIMIGO) {

            int x = 1920;
            int y = ThreadLocalRandom.current().nextInt(50, 701);

            adicionarInimigo(x, y);

            ultimoInimigoGerado = agora;

            System.out.println("Inimigo gerado!");
        }
    }

    @Override
    public synchronized int joinGame(String playerName) throws RemoteException {

        if (jogadores.size() >= MAX_JOGADORES ||
                statusPartida == StatusPartida.FINALIZADA) {
            return -1;
        }

        int playerId = jogadores.containsKey(1) ? 2 : 1;

        int yInicial = (playerId == 1) ? 300 : 500;

        PlayerData player = new PlayerData(100, yInicial);

        jogadores.put(playerId, player);
        nomes.put(playerId, playerName);

        System.out.println(playerName + " entrou na partida. ID: " + playerId);

        if (jogadores.size() == MAX_JOGADORES) {
            ultimoInimigoGerado = System.currentTimeMillis();
            statusPartida = StatusPartida.EM_ANDAMENTO;
            System.out.println("Partida iniciada!");
        }

        return playerId;
    }

    @Override
    public synchronized void leaveGame(int playerId) throws RemoteException {

        String nome = nomes.remove(playerId);

        PlayerData player = jogadores.remove(playerId);

        if (player != null) {
            System.out.println(nome + " saiu da partida.");
        }

        if (statusPartida == StatusPartida.EM_ANDAMENTO) {
            statusPartida = StatusPartida.FINALIZADA;
            System.out.println("Partida encerrada por desconexão.");
        }
    }
    private void movimentarInimigos() {
        for (InimigoEstado inimigo : inimigos) {
            inimigo.setX(inimigo.getX() - VELOCIDADE_INIMIGO);
        }
    }

    private void removerInimigosForaDaTela() {

        inimigos.removeIf(inimigo ->
                inimigo.getX() + INIMIGO_LARGURA < 0);
    }

    @Override
    public synchronized void sendInput(
            int playerId,
            PlayerInputData input
    ) throws RemoteException {

        if ((statusPartida != StatusPartida.EM_ANDAMENTO &&
                statusPartida != StatusPartida.PAUSADA) ||
                input == null) {
            return;
        }

        PlayerData player = jogadores.get(playerId);

        if (player == null) {
            return;
        }

        // Um jogador sem vidas não pode mais agir.
        if (player.vidas <= 0) {
            player.dx = 0;
            player.dy = 0;
            player.shooting = false;
            return;
        }

        // Armazena os comandos recebidos do cliente.
        player.dx = input.getDx();
        player.dy = input.getDy();
        player.shooting = input.isShooting();
    }

    @Override
    public synchronized void togglePause(int playerId) throws RemoteException {

        if (!jogadores.containsKey(playerId)) {
            return;
        }

        if (statusPartida == StatusPartida.EM_ANDAMENTO) {
            statusPartida = StatusPartida.PAUSADA;
        } else if (statusPartida == StatusPartida.PAUSADA) {
            statusPartida = StatusPartida.EM_ANDAMENTO;
        }
    }

    private synchronized void atualizarPartida() {

        if (statusPartida != StatusPartida.EM_ANDAMENTO) {
            return;
        }

        gerarInimigos();
        movimentarInimigos();
        removerInimigosForaDaTela();
        movimentarJogadores();
        processarDisparos();
        movimentarTiros();

        processarColisoesTirosInimigos();
        processarColisoesJogadoresInimigos();

        verificarFimDaPartida();
    }

    private void movimentarJogadores() {

        for (PlayerData player : jogadores.values()) {

            if (player.vidas <= 0) {
                continue;
            }

            int dx = player.dx;
            int dy = player.dy;

            // Evita velocidade diagonal superior à velocidade normal.
            if (dx != 0 && dy != 0) {
                double fator = 1.0 / Math.sqrt(2);

                dx = (int) Math.round(dx * fator);
                dy = (int) Math.round(dy * fator);

                if (dx == 0) dx = player.dx;
                if (dy == 0) dy = player.dy;
            }

            player.x += dx * VELOCIDADE_PLAYER;
            player.y += dy * VELOCIDADE_PLAYER;

            // Limites da área de jogo.
            player.x = Math.max(0, Math.min(1870, player.x));
            player.y = Math.max(0, Math.min(1030, player.y));
        }
    }

    private void processarDisparos() {

        long agora = System.currentTimeMillis();

        for (Map.Entry<Integer, PlayerData> entry : jogadores.entrySet()) {

            PlayerData player = entry.getValue();

            if (player.vidas <= 0 || !player.shooting) {
                continue;
            }

            if (agora - player.ultimoTiro < INTERVALO_TIRO) {
                continue;
            }

            int x = player.x + (PLAYER_LARGURA + PLAYER_ALTURA) / 2
                    - TIRO_LARGURA / 2;
            int y = player.y + PLAYER_ALTURA / 2 - TIRO_ALTURA / 2;

            tiros.add(new TiroEstado(
                    proximoIdTiro.getAndIncrement(),
                    x,
                    y,
                    entry.getKey()
            ));

            player.ultimoTiro = agora;
        }
    }

    private void movimentarTiros() {

        java.util.Iterator<TiroEstado> iterator = tiros.iterator();

        while (iterator.hasNext()) {

            TiroEstado tiro = iterator.next();

            tiro.setX(tiro.getX() + VELOCIDADE_TIRO);

            if (tiro.getX() > TIRO_LIMITE_X) {
                iterator.remove();
            }
        }
    }

    private void processarColisoesTirosInimigos() {

        java.util.Iterator<TiroEstado> iteradorTiros = tiros.iterator();

        while (iteradorTiros.hasNext()) {

            TiroEstado tiro = iteradorTiros.next();

            java.awt.Rectangle formaTiro = new java.awt.Rectangle(
                    tiro.getX(),
                    tiro.getY(),
                    TIRO_LARGURA,
                    TIRO_ALTURA
            );

            boolean atingiu = false;

            java.util.Iterator<InimigoEstado> iteradorInimigos =
                    inimigos.iterator();

            while (iteradorInimigos.hasNext()) {

                InimigoEstado inimigo = iteradorInimigos.next();

                java.awt.Rectangle formaInimigo = new java.awt.Rectangle(
                        inimigo.getX(),
                        inimigo.getY(),
                        INIMIGO_LARGURA,
                        INIMIGO_ALTURA
                );

                if (formaTiro.intersects(formaInimigo)) {
                    iteradorInimigos.remove();
                    pontuacaoCompartilhada++;
                    atingiu = true;
                    break;
                }
            }

            if (atingiu) {
                iteradorTiros.remove();
            }
        }
    }

    private void processarColisoesJogadoresInimigos() {

        for (PlayerData player : jogadores.values()) {

            if (player.vidas <= 0) {
                continue;
            }

            java.awt.Rectangle formaPlayer = new java.awt.Rectangle(
                    player.x,
                    player.y,
                    PLAYER_LARGURA,
                    PLAYER_ALTURA
            );

            java.util.Iterator<InimigoEstado> iteradorInimigos =
                    inimigos.iterator();

            while (iteradorInimigos.hasNext()) {

                InimigoEstado inimigo = iteradorInimigos.next();

                java.awt.Rectangle formaInimigo = new java.awt.Rectangle(
                        inimigo.getX(),
                        inimigo.getY(),
                        INIMIGO_LARGURA,
                        INIMIGO_ALTURA
                );

                if (formaPlayer.intersects(formaInimigo)) {
                    iteradorInimigos.remove();
                    player.vidas--;

                    if (player.vidas <= 0) {
                        player.vidas = 0;
                        player.dx = 0;
                        player.dy = 0;
                        player.shooting = false;
                        break;
                    }
                }
            }
        }
    }

    private void verificarFimDaPartida() {

        if (pontuacaoCompartilhada >= PONTUACAO_VITORIA) {
            statusPartida = StatusPartida.VITORIA;
            return;
        }

        boolean todosDestruidos = !jogadores.isEmpty();

        for (PlayerData player : jogadores.values()) {
            if (player.vidas > 0) {
                todosDestruidos = false;
                break;
            }
        }

        if (todosDestruidos) {
            statusPartida = StatusPartida.DERROTA;
        }
    }

    @Override
    public synchronized GameStateSnapshot getGameState()
            throws RemoteException {

        PlayerData dados1 = jogadores.get(1);
        PlayerData dados2 = jogadores.get(2);

        PlayerEstado player1 = criarEstado(dados1);
        PlayerEstado player2 = criarEstado(dados2);

        List<InimigoEstado> copiaInimigos = new ArrayList<>(inimigos);
        List<TiroEstado> copiaTiros = new ArrayList<>(tiros);

        return new GameStateSnapshot(
                player1,
                player2,
                copiaInimigos,
                copiaTiros,
                pontuacaoCompartilhada,
                statusPartida
        );
    }

    private PlayerEstado criarEstado(PlayerData player) {

        if (player == null) {
            return new PlayerEstado(0, 0, 0);
        }

        return new PlayerEstado(
                player.x,
                player.y,
                player.vidas
        );
    }

    @Override
    public synchronized boolean isGameRunning() throws RemoteException {
        return statusPartida == StatusPartida.EM_ANDAMENTO;
    }

    @Override
    public synchronized int getPlayerCount() throws RemoteException {
        return jogadores.size();
    }

    // Representação interna dos dados de cada jogador.
    private static class PlayerData {

        private int x;
        private int y;
        private int vidas = 3;

        private int dx;
        private int dy;

        private boolean shooting;

        private long ultimoTiro = 0;

        private PlayerData(int x, int y) {
            this.x = x;
            this.y = y;
        }
    }
}
