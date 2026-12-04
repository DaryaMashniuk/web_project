package com.example.photogallery.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class GameMove {
    private int x;
    private int y;
    private String result; // HIT или MISS
    private String playerUsername;
}
