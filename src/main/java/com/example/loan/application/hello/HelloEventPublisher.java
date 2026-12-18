package com.example.loan.application.hello;

/**
 * Hello World のイベント(CloudEvents)を送る。
 *
 * <p>送り方は 2 通りあり、Spring のプロファイルで切り替える。
 *
 * <ul>
 *   <li>既定: Kafka に直接送る({@link KafkaHelloEventPublisher})
 *   <li>プロファイル {@code dapr}: Dapr の pub/sub に送る({@link DaprHelloEventPublisher}。Ch7)
 * </ul>
 */
public interface HelloEventPublisher {

  String EVENT_TYPE = "loan.hello.v1";
  String EVENT_SOURCE = "/loan-application-service";

  /**
   * イベントを送り、送り先が受け取るまで待つ。
   *
   * @throws EventPublishException 送れなかったとき
   */
  HelloEvent publish(String message);
}
