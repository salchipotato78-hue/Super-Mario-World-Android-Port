package com.smwport.mario;

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.libsdl.app.SDLActivity;

/** Actividad del juego (SDL2). Encima de la superficie de SDL va la capa de botones. */
public class SmwActivity extends SDLActivity {
    private TouchPad pad;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pad = new TouchPad(this);
        addContentView(pad, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    protected void onPause() {
        if (pad != null) pad.releaseAll();   // evita teclas pegadas al salir
        super.onPause();
    }
}
