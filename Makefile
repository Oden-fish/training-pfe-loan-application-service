# 共通のターゲット(training-pfe-workshop の開発環境ガイド 3.4)。
# CI(GitHub Actions と Tekton)も、このターゲットを呼ぶだけにする。
SHELL := /bin/bash
.SHELLFLAGS := -eu -o pipefail -c
.DEFAULT_GOAL := help

APP_NAME := loan-application-service
MVNW := ./mvnw -B

# イメージの push 先(例: docker.io/<namespace>)。空のときは push せず、ローカルの Docker にだけ作る
REGISTRY ?=
IMAGE_TAG ?= sha-$(shell git rev-parse --short HEAD 2>/dev/null || echo dev)
IMAGE ?= $(if $(REGISTRY),$(REGISTRY)/)$(APP_NAME):$(IMAGE_TAG)

KAFKA_TOPIC := loan-application-events
COMPOSE := docker compose

##@ ビルドとテスト

.PHONY: help
help: ## ターゲットの一覧を表示する
	@awk 'BEGIN {FS = ":.*##"} /^[a-zA-Z0-9_-]+:.*##/ { printf "  \033[36m%-16s\033[0m %s\n", $$1, $$2 } /^##@/ { printf "\n%s\n", substr($$0, 5) }' $(MAKEFILE_LIST)

.PHONY: build
build: ## コンパイルとパッケージの作成(テストは実行しない)
	$(MVNW) package -DskipTests

.PHONY: test
test: ## 単体テスト(Testcontainers を使うテストを含む)
	$(MVNW) verify

.PHONY: lint
lint: ## フォーマットのチェック(Spotless)
	$(MVNW) spotless:check

.PHONY: fmt
fmt: ## フォーマットの自動修正(Spotless)
	$(MVNW) spotless:apply

.PHONY: run
run: ## アプリをローカルで起動する(http://localhost:8081、DevTools のホットリロードあり)
	$(MVNW) spring-boot:run

.PHONY: image
image: ## コンテナイメージを作る(Jib)。REGISTRY を指定すると push する
ifeq ($(strip $(REGISTRY)),)
	$(MVNW) package -DskipTests jib:dockerBuild -Dimage=$(IMAGE)
else
	$(MVNW) package -DskipTests jib:build -Dimage=$(IMAGE)
endif

.PHONY: clean
clean: ## ビルドの成果物を消す
	$(MVNW) clean

##@ 依存サービス(compose.yaml)

.PHONY: deps-up
deps-up: ## 依存サービスを起動し、Kafka のトピックを作る
	$(COMPOSE) up -d --wait
	$(COMPOSE) exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 \
	  --create --if-not-exists --topic $(KAFKA_TOPIC) --partitions 1 --replication-factor 1

.PHONY: deps-down
deps-down: ## 依存サービスを停止し、データも消す
	$(COMPOSE) down -v

.PHONY: deps-ps
deps-ps: ## 依存サービスの状態を表示する
	$(COMPOSE) ps

.PHONY: deps-logs
deps-logs: ## 依存サービスのログを表示する(Ctrl+C で終了)
	$(COMPOSE) logs -f

.PHONY: psql
psql: ## PostgreSQL に psql で接続する
	$(COMPOSE) exec postgres psql -U loan -d loan

.PHONY: kafka-consume
kafka-consume: ## Kafka のイベントを先頭から表示する(Ctrl+C で終了)
	$(COMPOSE) exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
	  --topic $(KAFKA_TOPIC) --from-beginning --formatter-property print.headers=true

.PHONY: kafka-publish
kafka-publish: ## Kafka にイベントを送る(例: make kafka-publish EVENT=dev/events/hello.txt)
	@test -n "$(EVENT)" || { echo "EVENT=<ファイル> を指定してください" >&2; exit 1; }
	$(COMPOSE) exec -T kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 \
	  --topic $(KAFKA_TOPIC) --reader-property parse.headers=true < $(EVENT)
