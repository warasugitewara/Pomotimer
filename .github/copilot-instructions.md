# プロジェクト参照情報 — Pomotimer

## 概要
Android ポモドーロタイマーアプリ。単一モジュール、Jetpack Compose + Material 3 Expressive。
バージョンの正は `gradle/libs.versions.toml` と `app/build.gradle.kts`（ここには書き写さない）。

## 変えてはいけないもの（既存ユーザーの更新に影響する）
- `applicationId`、パッケージ `com.example.pomodoro` と、マニフェストに載るクラス名（変えると設置済みウィジェットが消える）
- DataStore のキー文字列、Room の表定義（変えるなら版を上げて移行を書き、`app/schemas` と `ExistingInstallTest` を更新する）
- 通知チャンネル ID、FileProvider の authority

## 決めごと
- 時間の計算は `domain/TimerEngine` の純粋関数に置き、時刻は引数で渡す
- DataStore への書き込みは `write` を通す（メインスレッドで `edit` すると停止処理と固まることがある）
- 動きは `MaterialTheme.motionScheme` から取り、毎フレーム変わる値は描画フェーズで読む
- クラス名から生成されるクラスを足したら `app/proguard-rules.pro` を確認し、`assemblePreview` で動かす

## よく使うコマンド
```bash
./gradlew testDebugUnitTest   # テスト
./gradlew assemblePreview     # 実機確認用（別アプリとして入る）
./gradlew assembleRelease     # リリース（署名は local.properties）
```
