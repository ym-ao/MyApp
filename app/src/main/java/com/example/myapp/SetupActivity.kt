package com.example.myapp

import android.os.Bundle
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity

/** Grids, click points and reading the board: available under Assets > Grid & Click Points. */
class SetupActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Grids & click points"
        val root = FrameLayout(this).apply { id = 4711 }
        setContentView(root)
        supportActionBar?.hide()
        EdgeToEdge.apply(this, root)
        if (savedInstanceState == null) supportFragmentManager.beginTransaction().replace(4711, SetupFragment()).commit()
    }
}
