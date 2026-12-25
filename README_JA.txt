Nova Browser 2 - Android project

【GitHubへのアップロード】
1. ZIPを解凍します。
2. 解凍したフォルダの中身をすべて、GitHubリポジトリ Nova-Browser-2 のルートにアップロードします。
3. .github フォルダも含めてください（隠しフォルダです）。
4. GitHub Actions の "Build Nova Browser APK" を開き、Run workflow を実行します。
5. 成功した実行画面の Artifacts から Nova-Browser-APK をダウンロードします。
6. ダウンロードしたZIPを解凍し、app-debug.apk をインストールします。

【注意】
- ZIPファイルそのものをGitHubにアップロードしないでください。
- ZIPを解凍した「中身」をアップロードしてください。
- .github/workflows/build-apk.yml が必要です。
- これはWebViewベースのブラウザです。すべてのサイト、DRM、ログイン方式への対応を保証するものではありません。
- このプロジェクトはビルド環境での実機検証をまだ行っていません。
