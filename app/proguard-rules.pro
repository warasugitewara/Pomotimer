# ホーム画面ウィジェット（Glance）は次の2種類をクラス名から引数なしで生成する。
# ライブラリ側の規則はクラス名しか残さず、AGP 9 の R8 ではコンストラクタが消えて
# 「ウィジェットが読み込み中のまま」「ボタンを押しても無反応」になる。
-keepclassmembers class * extends androidx.work.InputMerger { <init>(); }
-keepclassmembers class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
