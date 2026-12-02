
package com.enzo.spaceshooter.rede;

import com.enzo.spaceshooter.Container;

import javax.swing.SwingUtilities;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Cliente RMI do Space Shooter.
 * Conecta ao servidor, entra na partida e aguarda
 * o segundo jogador para abrir a interface gráfica.
 *
 * Como executar:
 * java -cp target/classes com.enzo.spaceshooter.rede.ClienteRMI localhost Player1
 *
 * Argumentos opcionais:
 * args[0] — host do servidor (padrão: localhost)
 * args[1] — nome do jogador (padrão: Player)
 */
public class ClienteRMI {

    public static void main(String[] args) {

        String host = args.length > 0 ? args[0] : "localhost";
        String nomePlayer = args.length > 1 ? args[1] : "Player";

        try {
            // Localiza o RMI Registry no servidor
            Registry registry = LocateRegistry.getRegistry(
                    host, ServidorRMI.PORTA
            );

            // Busca o stub remoto de IGameSession
            IGameSession sessao = (IGameSession) registry.lookup(
                    ServidorRMI.NOME_SERVICO
            );

            System.out.println("[Cliente] Conectado ao servidor em " + host);
            System.out.println("[Cliente] Entrando na partida como '" + nomePlayer + "'...");

            // Tenta entrar na partida
            int playerId = sessao.joinGame(nomePlayer);

            if (playerId == -1) {
                System.out.println("[Cliente] Partida cheia ou não disponível. Encerrando.");
                return;
            }

            System.out.println("[Cliente] Entrou! id=" + playerId);
            System.out.println("[Cliente] Aguardando o início da partida...");

            // Aguarda a partida começar (máx. 60 segundos)
            long inicio = System.currentTimeMillis();

            while (!sessao.isGameRunning()) {

                if (System.currentTimeMillis() - inicio > 60_000) {
                    System.out.println("[Cliente] Tempo limite de espera atingido. Saindo.");
                    sessao.leaveGame(playerId);
                    return;
                }

                System.out.println("[Cliente] Aguardando o 2º jogador... ("
                        + sessao.getPlayerCount() + "/2)");

                Thread.sleep(2000);
            }

            System.out.println("[Cliente] Partida iniciada! Abrindo jogo...");

            // Abre a interface gráfica na Event Dispatch Thread
            SwingUtilities.invokeLater(() -> new Container(sessao, playerId));

        } catch (Exception e) {
            System.err.println("[Cliente] Erro: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
