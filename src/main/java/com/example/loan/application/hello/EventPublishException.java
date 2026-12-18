package com.example.loan.application.hello;

/** イベントを送れなかったことを表す。送り先(Kafka か Dapr)に依存しない形で、コントローラーに伝える。 */
public class EventPublishException extends RuntimeException {

  public EventPublishException(String message, Throwable cause) {
    super(message, cause);
  }
}
