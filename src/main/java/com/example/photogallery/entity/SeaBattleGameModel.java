package com.example.photogallery.entity;

import lombok.Data;
import java.util.UUID;

@Data
public class SeaBattleGameModel {
    private String id = UUID.randomUUID().toString();
    private String player1;
    private String player2;
    private String turn;
    private String status = "WAITING_FOR_OPPONENT";
    private String winner;
    private GameMove lastMove;

    private boolean player1Ready = false;
    private boolean player2Ready = false;

    private boolean[][] player1Ships = new boolean[10][10];
    private boolean[][] player2Ships = new boolean[10][10];

    private int[][] player1Hits = new int[10][10];
    private int[][] player2Hits = new int[10][10];

    public SeaBattleGameModel(String creatorUsername) {
        this.player1 = creatorUsername;
        this.turn = creatorUsername;
    }

    public void join(String opponentUsername) {
        this.player2 = opponentUsername;
        this.status = "SETTING_UP_SHIPS";
    }

    public boolean[][] getMyShips(String username) {
        if (username != null && username.equals(player1)) {
            return player1Ships;
        } else if (username != null && username.equals(player2)) {
            return player2Ships;
        }
        return new boolean[10][10];
    }
}