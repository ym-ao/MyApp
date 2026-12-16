package com.example.myapp

import android.os.Bundle
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity

/** Grids, click points and reading the board: the legacy direct-entry wrapper. */
class SetupActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Grids & click points"
        setContentView(FrameLayout(this).apply { id = 4711 })
        if (savedInstanceState == null) supportFragmentManager.beginTransaction().replace(4711, SetupFragment()).commit()
    }
}
