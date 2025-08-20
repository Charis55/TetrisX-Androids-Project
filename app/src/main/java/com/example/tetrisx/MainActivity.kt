package com.example.tetrisx

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Enable fullscreen immersive mode
        enableEdgeToEdge()

        val prefs = getSharedPreferences("tetris_prefs", Context.MODE_PRIVATE)
        val savedHighScore = prefs.getInt("high_score", 0)

        setContent {
            var splashStep by remember { mutableStateOf(0) }

            when (splashStep) {
                0 -> SplashScreen("TetrisX") { splashStep = 1 }
                1 -> SplashScreen("CharisCorp") { splashStep = 2 }
                else -> TetrisApp(prefs, savedHighScore)
            }
        }
    }
}

// ------------------ GAME CONSTANTS ------------------

const val ROWS = 20
const val COLS = 10

val COLORS = listOf(
    Color.Cyan, Color.Yellow, Color.Magenta,
    Color.Green, Color.Red, Color.Blue, Color(0xFFFFA500) // Orange
)

val SHAPES = listOf(
    listOf(listOf(1, 1, 1, 1)), // I
    listOf(listOf(1, 1), listOf(1, 1)), // O
    listOf(listOf(0, 1, 0), listOf(1, 1, 1)), // T
    listOf(listOf(0, 1, 1), listOf(1, 1, 0)), // S
    listOf(listOf(1, 1, 0), listOf(0, 1, 1)), // Z
    listOf(listOf(1, 0, 0), listOf(1, 1, 1)), // J
    listOf(listOf(0, 0, 1), listOf(1, 1, 1))  // L
)

// ------------------ COMPOSABLES ------------------

@Composable
fun TetrisApp(prefs: android.content.SharedPreferences, savedHighScore: Int) {
    var board by remember { mutableStateOf(Array(ROWS) { IntArray(COLS) }) }
    var shape by remember { mutableStateOf(randomShape()) }
    var posX by remember { mutableStateOf(COLS / 2 - 2) }
    var posY by remember { mutableStateOf(0) }
    var score by remember { mutableStateOf(0) }
    var highScore by remember { mutableStateOf(savedHighScore) }
    var isGameOver by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }

    val animatedY by animateFloatAsState(
        targetValue = posY.toFloat(),
        animationSpec = tween(durationMillis = 480),
        label = "fallAnimation"
    )

    // Game loop
    LaunchedEffect(score, isPaused, isGameOver) {
        while (!isGameOver) {
            val fallSpeed = max(150L, 500L - (score / 1000) * 50L)
            delay(fallSpeed)
            if (!isPaused) {
                if (canMove(board, shape, posX, posY + 1)) {
                    posY++
                } else {
                    placeShape(board, shape, posX, posY)
                    val (newBoard, linesCleared) = clearLines(board)
                    board = newBoard
                    if (linesCleared > 0) {
                        score += when (linesCleared) {
                            1 -> 100
                            2 -> 300
                            3 -> 500
                            else -> 800
                        }
                        if (score > highScore) {
                            highScore = score
                            prefs.edit().putInt("high_score", highScore).apply()
                        }
                    }
                    shape = randomShape()
                    posX = COLS / 2 - 2
                    posY = 0
                    if (!canMove(board, shape, posX, posY)) {
                        isGameOver = true
                    }
                }
            }
        }
    }

    val insets = WindowInsets.navigationBars
    val bottomPadding = with(LocalDensity.current) { insets.getBottom(LocalDensity.current).toDp() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(top = 32.dp, bottom = bottomPadding), // only safe padding
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControlButton(if (isPaused) "Resume" else "Pause") { isPaused = !isPaused }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Score: $score",
                    color = Color.Cyan,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        shadow = Shadow(Color.Blue, blurRadius = 8f)
                    )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "High: $highScore",
                    color = Color.Yellow,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        shadow = Shadow(Color.Red, blurRadius = 6f)
                    )
                )
            }

            ControlButton("Reset") {
                board = Array(ROWS) { IntArray(COLS) }
                shape = randomShape()
                posX = COLS / 2 - 2
                posY = 0
                score = 0
                isGameOver = false
            }
        }

        // Game board fills all available space ABOVE controls
        Box(
            modifier = Modifier
                .weight(1f, fill = true) // take remaining space
                .fillMaxWidth()
                .align(Alignment.CenterHorizontally)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellPx = size.width / COLS
                val rowsVisible = (size.height / cellPx).toInt()
                val startRow = max(0, ROWS - rowsVisible)

                // Fixed blocks
                for (r in startRow until ROWS) {
                    for (c in 0 until COLS) {
                        if (board[r][c] != 0) {
                            drawRect(
                                color = COLORS[board[r][c] - 1],
                                topLeft = Offset(c * cellPx, (r - startRow) * cellPx),
                                size = androidx.compose.ui.geometry.Size(cellPx, cellPx)
                            )
                        }
                    }
                }

                // Falling shape
                for (sy in shape.indices) {
                    for (sx in shape[sy].indices) {
                        if (shape[sy][sx] != 0) {
                            val globalY = animatedY + sy
                            if (globalY.toInt() in startRow until ROWS) {
                                val drawX = (posX + sx) * cellPx
                                val drawY = (globalY - startRow) * cellPx
                                drawRect(
                                    color = COLORS[shape[sy][sx] - 1],
                                    topLeft = Offset(drawX, drawY),
                                    size = androidx.compose.ui.geometry.Size(cellPx, cellPx)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Controls row - sits at bottom, blocks stop above
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ControlButton("◀") { if (canMove(board, shape, posX - 1, posY)) posX-- }
            ControlButton("▶") { if (canMove(board, shape, posX + 1, posY)) posX++ }
            ControlButton("⟳") {
                val rotated = rotateShape(shape)
                if (canMove(board, rotated, posX, posY)) shape = rotated
            }
            ControlButton("▼") { if (canMove(board, shape, posX, posY + 1)) posY++ }
            ControlButton("⤓") { while (canMove(board, shape, posX, posY + 1)) posY++ }
        }

        if (isGameOver) {
            Text(
                "GAME OVER",
                color = Color.Red,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    shadow = Shadow(Color.Black, blurRadius = 12f)
                )
            )
        }
    }
}

// ------------------ SPLASH SCREEN ------------------

@Composable
fun SplashScreen(text: String, onTimeout: () -> Unit) {
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(true) {
        visible = true
        delay(2000)
        visible = false
        delay(500)
        onTimeout()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(1000)),
            exit = fadeOut(animationSpec = tween(1000))
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.Cyan,
                    shadow = Shadow(Color.Magenta, blurRadius = 14f)
                )
            )
        }
    }
}

// ------------------ HELPERS ------------------

@Composable
fun ControlButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.padding(4.dp)) {
        Text(text)
    }
}

fun randomShape(): List<List<Int>> {
    val baseShape = SHAPES[Random.nextInt(SHAPES.size)]
    val colorIndex = Random.nextInt(COLORS.size) + 1 // 1-based index
    return baseShape.map { row -> row.map { if (it == 1) colorIndex else 0 } }
}

fun canMove(board: Array<IntArray>, shape: List<List<Int>>, x: Int, y: Int): Boolean {
    for (r in shape.indices) {
        for (c in shape[r].indices) {
            if (shape[r][c] != 0) {
                val newX = x + c
                val newY = y + r
                if (newX !in 0 until COLS || newY !in 0 until ROWS) return false
                if (board[newY][newX] != 0) return false
            }
        }
    }
    return true
}

fun placeShape(board: Array<IntArray>, shape: List<List<Int>>, x: Int, y: Int) {
    for (r in shape.indices) {
        for (c in shape[r].indices) {
            if (shape[r][c] != 0) {
                board[y + r][x + c] = shape[r][c]
            }
        }
    }
}

fun clearLines(board: Array<IntArray>): Pair<Array<IntArray>, Int> {
    val newBoard = board.filter { row -> row.any { it == 0 } }.toMutableList()
    val cleared = ROWS - newBoard.size
    repeat(cleared) { newBoard.add(0, IntArray(COLS)) }
    return newBoard.toTypedArray() to cleared
}

fun rotateShape(shape: List<List<Int>>): List<List<Int>> {
    val rows = shape.size
    val cols = shape[0].size
    val rotated = List(cols) { MutableList(rows) { 0 } }
    for (r in shape.indices) {
        for (c in shape[r].indices) {
            rotated[c][rows - r - 1] = shape[r][c]
        }
    }
    return rotated
}