package com.example.photogallery.controller;

import com.example.photogallery.entity.GameMove;
import com.example.photogallery.entity.SeaBattleGameModel;
import com.example.photogallery.service.SeaBattleService;
import lombok.RequiredArgsConstructor;
import org.springframework.graphql.data.method.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequiredArgsConstructor
public class SeaBattleGraphQlController {

    private final SeaBattleService seaBattleService;

    @QueryMapping
    public Optional<SeaBattleGameModel> getGame(@Argument String id) {
        return seaBattleService.getGame(id);
    }

    @QueryMapping
    public List<SeaBattleGameModel> getActiveGames() {
        return seaBattleService.getActiveGames();
    }

    // ==================== MUTATIONS ====================
    @MutationMapping
    public SeaBattleGameModel createGame(@AuthenticationPrincipal String username) {
        String user = (username != null) ? username : "Player1";
        return seaBattleService.createGame(user);
    }

    @MutationMapping
    public SeaBattleGameModel joinGame(@Argument String gameId, @AuthenticationPrincipal String username) {
        String user = (username != null) ? username : "Player2";
        return seaBattleService.joinGame(gameId, user);
    }

    @MutationMapping
    public GameMove fireShot(@Argument String gameId, @Argument int x, @Argument int y, @AuthenticationPrincipal String username) {
        String user = (username != null) ? username : "Player1";
        return seaBattleService.fireShot(gameId, user, x, y);
    }

    @SubscriptionMapping
    public Flux<SeaBattleGameModel> gameUpdated(@Argument String gameId) {
        return seaBattleService.getGameUpdatesFlux(gameId);
    }

    @SubscriptionMapping
    public Flux<GameMove> shotFired(@Argument String gameId) {
        return seaBattleService.getMovesFlux();
    }

    @SchemaMapping(typeName = "SeaBattleGame", field = "myShips")
    public List<List<Boolean>> myShips(SeaBattleGameModel game, @AuthenticationPrincipal String username) {
        boolean[][] board = game.getMyShips(username);
        List<List<Boolean>> result = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            List<Boolean> row = new ArrayList<>();
            for (int j = 0; j < 10; j++) {
                row.add(board[i][j]);
            }
            result.add(row);
        }
        return result;
    }

    @MutationMapping
    public SeaBattleGameModel placeShips(@Argument String gameId,
                                         @Argument List<Map<String, Integer>> ships,
                                         @AuthenticationPrincipal String username) {
        String user = (username != null) ? username : "Player1";
        return seaBattleService.placeShips(gameId, user, ships);
    }
}
