package com.example.photogallery.service;


import com.example.photogallery.entity.GameMove;
import com.example.photogallery.entity.SeaBattleGameModel;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SeaBattleService {

    private final Map<String, SeaBattleGameModel> games = new ConcurrentHashMap<>();

    private final Sinks.Many<SeaBattleGameModel> gameSink = Sinks.many().multicast().directBestEffort();
    private final Sinks.Many<GameMove> moveSink = Sinks.many().multicast().directBestEffort();

    public SeaBattleGameModel createGame(String username) {
        SeaBattleGameModel game = new SeaBattleGameModel(username);
        games.put(game.getId(), game);
        gameSink.tryEmitNext(game);
        return game;
    }

    public SeaBattleGameModel joinGame(String gameId, String username) {
        SeaBattleGameModel game = games.get(gameId);
        if (game == null) throw new RuntimeException("Игра не найдена");
        if (game.getPlayer1().equals(username)) return game;

        game.join(username);
        gameSink.tryEmitNext(game);
        return game;
    }

    public GameMove fireShot(String gameId, String shooter, int x, int y) {
        SeaBattleGameModel game = games.get(gameId);
        if (game == null) throw new RuntimeException("Игра не найдена");
        if (!"IN_PROGRESS".equals(game.getStatus())) throw new RuntimeException("Игра ещё не началась или завершена");
        if (!game.getTurn().equals(shooter)) throw new RuntimeException("Сейчас не ваш ход!");

        boolean isShooterPlayer1 = shooter.equals(game.getPlayer1());
        boolean[][] targetShips = isShooterPlayer1 ? game.getPlayer2Ships() : game.getPlayer1Ships();
        int[][] hitsGrid = isShooterPlayer1 ? game.getPlayer1Hits() : game.getPlayer2Hits();

        boolean hit = targetShips[x][y];
        hitsGrid[x][y] = hit ? 2 : 1;
        String result = hit ? "HIT" : "MISS";

        GameMove move = new GameMove(x, y, result, shooter);
        game.setLastMove(move);

        if (!hit) {
            game.setTurn(isShooterPlayer1 ? game.getPlayer2() : game.getPlayer1());
        }

        if (checkWin(targetShips, hitsGrid)) {
            game.setStatus("FINISHED");
            game.setWinner(shooter);
        }

        moveSink.tryEmitNext(move);
        gameSink.tryEmitNext(game);

        return move;
    }

    private boolean checkWin(boolean[][] ships, int[][] hits) {
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                if (ships[i][j] && hits[i][j] != 2) return false;
            }
        }
        return true;
    }

    public Optional<SeaBattleGameModel> getGame(String id) {
        return Optional.ofNullable(games.get(id));
    }

    public List<SeaBattleGameModel> getActiveGames() {
        return new ArrayList<>(games.values());
    }

    public Flux<SeaBattleGameModel> getGameUpdatesFlux(String gameId) {
        return gameSink.asFlux().filter(g -> g.getId().equals(gameId));
    }

    public Flux<GameMove> getMovesFlux() {
        return moveSink.asFlux();
    }

    public SeaBattleGameModel placeShips(String gameId, String username, List<Map<String, Integer>> coordinates) {
        SeaBattleGameModel game = games.get(gameId);
        if (game == null) throw new RuntimeException("Игра не найдена");
        if (!"SETTING_UP_SHIPS".equals(game.getStatus()) && !"WAITING_FOR_OPPONENT".equals(game.getStatus())) {
            throw new RuntimeException("Расстановка кораблей уже завершена!");
        }

        if (coordinates == null || coordinates.size() != 20) {
            throw new RuntimeException("Неверное количество палуб! Должно быть ровно 20 палуб (1x4, 2x3, 3x2, 4x1).");
        }

        boolean isPlayer1 = username.equals(game.getPlayer1());
        boolean[][] targetShips = isPlayer1 ? game.getPlayer1Ships() : game.getPlayer2Ships();

        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                targetShips[i][j] = false;
            }
        }

        for (Map<String, Integer> coord : coordinates) {
            int x = coord.get("x");
            int y = coord.get("y");
            if (x >= 0 && x < 10 && y >= 0 && y < 10) {
                targetShips[x][y] = true;
            }
        }

        if (isPlayer1) {
            game.setPlayer1Ready(true);
        } else {
            game.setPlayer2Ready(true);
        }

        if (game.isPlayer1Ready() && game.isPlayer2Ready()) {
            game.setStatus("IN_PROGRESS");
        }

        gameSink.tryEmitNext(game);
        return game;
    }


}
