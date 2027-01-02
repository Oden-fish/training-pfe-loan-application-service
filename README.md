# training-pfe-loan-application-service

与信審査アプリ: 融資申込の受付と審査ワークフロー (Spring Boot)

> **現在は Hello World の段階です。** 開発環境が動くことと、依存サービスに接続できることを確かめるための最小限のコードだけが入っています。申込と審査の機能は、これから実装します。

| 項目 | 内容 |
|---|---|
| 言語 | Java 25、Spring Boot 4.2(ビルドは Maven Wrapper の `./mvnw`) |
| アプリのポート | 8081 |
| 依存サービス | PostgreSQL(DB)、Kafka(イベントの送信)、WireMock(信用情報機関の API の模擬)、flagd(機能フラグ) |
| Dapr(Ch7) | プロファイル `dapr` で、イベントを Kafka に直接ではなく Dapr の pub/sub に送る(Dapr の Spring Boot starter の `DaprClient`) |
| DB のスキーマ | Flyway で管理する(`src/main/resources/db/migration/`)。アプリの起動時に適用される |
| カタログ(Backstage) | `catalog-info.yaml`(サービスと API の情報)と `api/openapi.yaml`(API の定義)。API を変えるときは、一緒に変える |

## 開発環境

標準の開発環境は「Windows の VS Code から Remote-SSH で RHEL 10 のサーバーにつなぎ、その上で Dev Container を動かす」構成です。PC とサーバーの準備は、`training-pfe-workshop` リポジトリの開発環境ガイド(`docs/dev-environment/`)の 1章と 2章を参照してください。この README では、このリポジトリに固有の手順を説明します。

### 1. クローンして Dev Container で開く

サーバーの上でクローンします(`GH_OWNER` は開発環境ガイドの 3.1 で設定した Owner)。

```bash
cd ~/work
gh repo clone "$GH_OWNER/training-pfe-loan-application-service"
```

1. VS Code で **File → Open Folder...** を選び、`~/work/training-pfe-loan-application-service` を開きます。
2. 通知の **Reopen in Container** をクリックします(またはコマンドパレットから **Dev Containers: Reopen in Container**)。
3. 初回はイメージの取得、ツールのインストール、`.devcontainer/post-create.sh`(kind のインストールなど)の実行で数分かかります。

VS Code のターミナル(コンテナの中)で、ツールが使えることを確認します。

```bash
java -version            # 25
docker version           # Client と Server の両方が表示される(サーバーの Docker Engine を使っている)
docker compose version
kubectl version --client
helm version
kind version
gh auth status           # サーバーでのログインが引き継がれている
```

### 2. ビルドと単体テスト

```bash
make help    # ターゲットの一覧
make build   # コンパイルと jar の作成
make test    # 単体テスト(Testcontainers を使うテストを含む)
make lint    # フォーマットのチェック(Spotless)。指摘があれば make fmt で直す
```

初回の `make build` は、Maven 本体と依存ライブラリをダウンロードするので時間がかかります。ダウンロードしたものは Docker の volume(`pfe-m2-cache`)に保存されるので、コンテナを作り直しても再取得しません。

`make test` では次の 2 種類のテストが動きます。

| テスト | 内容 |
|---|---|
| `HelloControllerTest` | コントローラーだけの単体テスト。DB、イベントの送信、機能フラグはモックにする |
| `DaprHelloEventPublisherTest` | Dapr の pub/sub への送信。`DaprClient` をモックにして、CloudEvents の属性をメタデータで渡すことを確認する |
| `FeatureFlagsTest` | 機能フラグの評価。flagd の代わりに OpenFeature のメモリ上のプロバイダーを使う |
| `HelloIntegrationTest` | アプリ全体を起動するテスト。Testcontainers が PostgreSQL(`postgres:19.0`)と Kafka(`apache/kafka:4.3.2`)のコンテナを起動し、Flyway のマイグレーションを適用した DB から読めることと、Kafka にイベントを送れることを確認する |

テストの実行中に別のターミナルで `docker ps` を実行すると、Testcontainers が起動した `postgres`、`apache/kafka`、`testcontainers/ryuk` のコンテナが見えます。テストが終わると自動で削除されます。

### 3. ローカルで起動して API を呼ぶ

依存サービスを起動してから、アプリを起動します。

```bash
make deps-up   # PostgreSQL、Kafka、WireMock、flagd を起動し、Kafka のトピック loan-application-events を作る
make deps-ps   # flagd 以外の 3 つが (healthy) になっていることを確認する(flagd はヘルスチェックが無いので running)
make run       # http://localhost:8081 で起動する(ソースを保存すると DevTools が再起動する)
```

別のターミナルで API を呼びます。VS Code で `api/hello.http` を開き、**Send Request** をクリックしても同じです。

```bash
curl -s http://localhost:8081/hello
# {"service":"loan-application-service","message":"Hello, World"}

curl -s http://localhost:8081/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}

curl -s http://localhost:8089/ping   # 信用情報機関の模擬(WireMock)
# {"service":"credit-bureau (WireMock)","status":"ok"}
```

DB と Kafka の中身も確認します。

```bash
make psql
```

```sql
SELECT * FROM greeting;                                       -- Hello, World の行がある
SELECT version, description, success FROM flyway_schema_history;  -- V1 が success = t
\q
```

アプリから Kafka にイベント(CloudEvents の binary モード)を送り、届いたことを確認します。

```bash
curl -s -X POST http://localhost:8081/hello/events \
  -H 'Content-Type: application/json' -d '{"message":"Hello, Kafka"}'
# {"id":"<UUID>","type":"loan.hello.v1","message":"Hello, Kafka"}

make kafka-consume   # ヘッダー(ce_type など)と値が表示される。Ctrl+C で終了
```

Kafka が止まっていると、数秒後に 503 が返ります(`docker compose stop kafka` で試せます)。

機能フラグ(OpenFeature)も試せます。`dev/flags/flags.json` の `applicationsOpen` の `defaultVariant` を `disabled` にして保存すると、数秒後から `POST /hello/events` が 503(`applications are closed`)を返します。アプリと flagd の再起動は要りません。`enabled` に戻すと元に戻ります。

終わったら停止します。依存サービスのデータは消えます。

```bash
# make run は Ctrl+C で停止する
make deps-down
```

### 4. コンテナイメージを作る

```bash
make image                      # Jib でイメージを作り、サーバーの Docker に入れる(push しない)
docker images loan-application-service
```

タグは `sha-<コミットの短い SHA>` です。作ったイメージは次のように起動できます(`make deps-up` で依存サービスを起動しておく)。

```bash
docker run --rm --network=host loan-application-service:sha-<SHA>
```

`REGISTRY` を指定すると、そのレジストリに push します(例: `make image REGISTRY=docker.io/<namespace>`)。事前に `docker login` が必要です。勉強会では CI が push するので、手元で push する必要はありません。

イメージには、コミットの時刻のラベル(`platform.example.com/committed-at`)を付けます。コミットから環境に出るまでの時間(DORA メトリクスの「変更のリードタイム」。Ch9)を測るためです。

### PC のブラウザで開く

Dev Container の中で起動したアプリ(8081)と WireMock(8089)は、VS Code が PC に転送します。**PORTS** ビューで転送先のアドレスを確認し、ブラウザで開いてください(例: `http://localhost:8081/hello`)。

## make のターゲット

| ターゲット | 内容 |
|---|---|
| `make help` | ターゲットの一覧を表示する |
| `make build` | コンパイルと jar の作成(`./mvnw package -DskipTests`) |
| `make test` | 単体テスト(`./mvnw verify`) |
| `make lint` / `make fmt` | フォーマットのチェックと自動修正(Spotless、google-java-format) |
| `make run` | アプリをローカルで起動する(`./mvnw spring-boot:run`) |
| `make image` | コンテナイメージを作る(Jib)。`REGISTRY` を指定すると push する |
| `make scan` | イメージの脆弱性を調べる(Trivy)。直し方のある CRITICAL があれば失敗する。基準は `SCAN_SEVERITY` で変えられる(例: `SCAN_SEVERITY=HIGH,CRITICAL`) |
| `make sbom` / `make sign` | SBOM(イメージに入っている部品の一覧)を `bin/sbom.cdx.json` に作る(Syft)/ push したイメージに署名し、SBOM を付ける(cosign)。どちらも `training-pfe-workshop` の `docs/extra/03-supply-chain.md` |
| `make sonar` | ソースコードを SonarQube で解析する。`SONAR_HOST_URL` と `SONAR_TOKEN` を環境変数で渡す(`training-pfe-workshop` の `docs/extra/04-sonarqube.md`) |
| `make release-image` / `make print-version` | タグ `v1.2.3` のコミットで、このコミットのイメージ(`sha-<短い SHA>`)に `1.2.3` のタグを追加する(作り直さない)/ このコミットのイメージのタグを表示する。どちらも CI が使う(`training-pfe-workshop` の Ch4-4) |
| `make clean` | ビルドの成果物を消す |
| `make deps-up` / `make deps-down` | 依存サービス(`compose.yaml`)の起動と停止 |
| `make deps-ps` / `make deps-logs` | 依存サービスの状態とログ |
| `make psql` | PostgreSQL に接続する |
| `make kafka-consume` / `make kafka-publish EVENT=<ファイル>` | Kafka のイベントの表示と送信 |

`make conformance`(API の conformance テスト)は、OpenAPI の定義を作るときに追加します。

## ディレクトリ構成

```
.devcontainer/          Dev Container の定義と、初回に実行するスクリプト
.mvn/wrapper/           Maven Wrapper の設定(使う Maven のバージョン)
api/                    動作確認用の .http ファイル(今後 OpenAPI の定義も置く)
dev/events/             Kafka に送るサンプルのイベント
dev/flags/              flagd のフラグの定義(ローカル用)
dev/wiremock/mappings/  WireMock のスタブ(信用情報機関の API の模擬)
src/main/java/          アプリのコード
src/main/resources/     設定(application.yaml)と Flyway のマイグレーション
src/test/java/          テスト
compose.yaml            ローカルの依存サービス
Makefile                共通のターゲット(CI も同じターゲットを呼ぶ)
```

## 設定

既定値は、ローカルの依存サービス(`compose.yaml`)の接続情報です。クラスター上では環境変数で上書きします。

| 設定 | 既定値 | 上書きする環境変数 |
|---|---|---|
| DB の URL | `jdbc:postgresql://localhost:5432/loan` | `SPRING_DATASOURCE_URL` |
| DB のユーザー / パスワード | `loan` / `loan`(ローカル専用) | `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` |
| Kafka の接続先 | `localhost:9092` | `SPRING_KAFKA_BOOTSTRAP_SERVERS` |
| イベントを送るトピック | `loan-application-events` | `LOAN_EVENTS_TOPIC` |
| ポート | `8081` | `SERVER_PORT` |
| イベントの送り方 | Kafka に直接送る。プロファイル `dapr` では Dapr の pub/sub に送る(サイドカーは `localhost:3500` / `50001`) | `SPRING_PROFILES_ACTIVE=dapr` |
| Dapr の pub/sub(Component)の名前 | `loan-pubsub` | `LOAN_EVENTS_PUBSUB_NAME` |
| flagd の接続先 | 無し(フラグはすべて既定値)。`make run` は `localhost` を指定する | `FLAGD_HOST` / `FLAGD_PORT`(既定 8013) |

機能フラグ:

| フラグ | 既定値 | 内容 |
|---|---|---|
| `applicationsOpen` | `true` | `false` のときは、`POST /hello/events` が 503 を返す(申込の受付を止める) |

プロファイル `dapr` は、Dapr のサイドカーと一緒に動かすためのものです。ローカルでは使わず、KinD で確かめます(`training-pfe-workshop` の Ch7-1)。

## バージョン

ツールとイメージのバージョンは `training-pfe-workshop` の `versions.env` に合わせています。変えるときは、次のファイルをそろえて更新してください。

| 対象 | ファイル |
|---|---|
| Spring Boot、Jib、Dapr の SDK、OpenFeature | `pom.xml` |
| Maven | `.mvn/wrapper/maven-wrapper.properties` |
| JDK、kubectl、Helm、GitHub CLI | `.devcontainer/devcontainer.json` |
| kind | `.devcontainer/post-create.sh` |
| PostgreSQL、Kafka、WireMock、flagd | `compose.yaml`、`src/test/java/.../TestcontainersConfiguration.java`(PostgreSQL、Kafka) |

## トラブルシューティング

| 症状 | 原因と対処 |
|---|---|
| `make test` が `Could not find a valid Docker environment` で失敗する | コンテナの中で `docker ps` が動くか確認する。動かない場合は、サーバーのユーザーが `docker` グループに入っているか確認する(開発環境ガイド 2.4) |
| `make run` で `Connection to localhost:5432 refused` | 依存サービスが起動していない。`make deps-up` を実行する |
| `make run` で `Address already in use` | 8081 を使うアプリがすでに動いている。`ss -ltnp \| grep 8081` で確認する |
| `make deps-up` で `port is already allocated` | 別のリポジトリの依存サービスが動いている。そのリポジトリで `make deps-down` を実行する |
| 起動時に Flyway が「PostgreSQL 19 は新しすぎる(テストされていない)」という趣旨の警告を出す | Spring Boot が管理する Flyway が、PostgreSQL 19 をまだ正式にサポートしていないため。マイグレーションが成功していれば(`flyway_schema_history` の `success` が `t`)、警告だけで動作には影響しない |
