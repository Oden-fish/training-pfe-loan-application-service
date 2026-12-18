package com.example.loan.application.feature;

import static org.assertj.core.api.Assertions.assertThat;

import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** flagd は使わず、OpenFeature のメモリ上のプロバイダーでフラグの値を決める。 */
class FeatureFlagsTest {

  @Test
  void defaultsToOpenWithoutFlagd() {
    assertThat(new FeatureFlags("", "test-default").applicationsOpen()).isTrue();
  }

  @Test
  void readsFlagFromProvider() {
    var flag =
        Flag.<Boolean>builder()
            .variant("on", true)
            .variant("off", false)
            .defaultVariant("off")
            .build();
    OpenFeatureAPI.getInstance()
        .setProviderAndWait(
            "test-memory", new InMemoryProvider(Map.of(FeatureFlags.APPLICATIONS_OPEN, flag)));

    assertThat(new FeatureFlags("", "test-memory").applicationsOpen()).isFalse();
  }
}
