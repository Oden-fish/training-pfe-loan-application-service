package com.example.loan.application.feature;

import dev.openfeature.contrib.providers.flagd.FlagdProvider;
import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 機能フラグ(OpenFeature)。このサービスで使うフラグを評価する。
 *
 * <p>フラグの値は flagd が返す。flagd の接続先は、flagd のプロバイダーが環境変数(FLAGD_HOST、FLAGD_PORT など)から読む。 FLAGD_HOST
 * が無いとき(ローカルで flagd を起動していないときなど)は flagd に接続せず、すべてのフラグがコードに書いた既定値になる。
 */
@Component
public class FeatureFlags {

  /** off のときは、新しい申込(Hello World ではイベントの送信)を受け付けない。 */
  public static final String APPLICATIONS_OPEN = "applicationsOpen";

  private static final Logger log = LoggerFactory.getLogger(FeatureFlags.class);

  private final OpenFeatureAPI api = OpenFeatureAPI.getInstance();
  private final Client client;

  public FeatureFlags(
      @Value("${FLAGD_HOST:}") String flagdHost,
      @Value("${spring.application.name}") String applicationName) {
    if (flagdHost.isBlank()) {
      log.info("feature flags: FLAGD_HOST is not set, using default values");
    } else {
      // 接続は裏で行うので、flagd がまだ起動していなくても失敗しない(つながるまではフラグの既定値を使う)
      api.setProvider(new FlagdProvider());
      log.info("feature flags: using flagd ({})", flagdHost);
    }
    this.client = api.getClient(applicationName);
  }

  /** 申込を受け付けるか。評価できないとき(flagd に接続できないなど)は true。 */
  public boolean applicationsOpen() {
    return client.getBooleanValue(APPLICATIONS_OPEN, true);
  }

  @PreDestroy
  void shutdown() {
    api.shutdown();
  }
}
