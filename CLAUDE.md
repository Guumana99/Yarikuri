# 年間やりくり帳 — 作業ガイド

給料日から計画できる、年間の収支計画 Android アプリ。Kotlin / Jetpack Compose / Material 3 / Room / Hilt。
パッケージは `com.studioguu.nenkanyarikuri`。

仕様と経緯は `docs/` にある。必要なものを読むこと。

| 知りたいこと | ファイル |
|---|---|
| 今のアプリの仕様 | `docs/アプリ仕様.md` |
| 決めたことと経緯、進み具合 | `docs/決定事項.md` |
| 設定画面 | `docs/設定画面_仕様.md` |
| CSV | `docs/CSV_仕様.md` |
| お知らせ通知（1.1.0） | `docs/お知らせ通知_仕様.md` |
| 開発のルール | `docs/開発ルール.md` |
| 見た目（色・文字・形・撮り直し） | `docs/デザイン.md` |

## 作業のルール（厳守）

- テストは変更した所と影響する所だけ。全件テスト（`./gradlew test` をまるごと）はしない。`--tests` で対象を絞る。
- feature ブランチで作業し、main へのマージはユーザーが確認してから。
- エミュレータでは、ほかのアプリ（PocketGarden など）を止めたり閉じたりしない。使われていたら確認を止めて報告する。「◯分空いたら始める」のような待ち方はしない。
- 実機には入れない（入れ替えはユーザーが行う）。
- エミュレータの設定（文字の大きさ、画面の向き、言語など）を変えたら、終わる前に必ず元に戻す。途中で止めるときも戻してから止める。

## コマンド

Git Bash で実行する。PATH の `java` が古いときは、先に `JAVA_HOME` に JDK 17 以上を設定する。

```bash
# ビルド（デバッグ APK）
timeout 560 ./gradlew assembleDebug --console=plain
```

```bash
# 影響範囲だけテスト
timeout 560 ./gradlew testDebugUnitTest --tests "*LedgerTest" --tests "*CsvTest" --console=plain
```

- 結果は `app/build/test-results/testDebugUnitTest/*.xml`。

## 基本

- 報告・途中経過・質問は日本語で書く。
- コードとコメントは英語。コミットログは日本語でよい。
