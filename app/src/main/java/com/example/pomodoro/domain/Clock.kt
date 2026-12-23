package com.example.pomodoro.domain

import java.util.Locale

/** 残り秒数を "25:00" 形式にする。60分以上もそのまま分で表す（例: "120:00"）。 */
fun formatClock(seconds: Long): String = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
