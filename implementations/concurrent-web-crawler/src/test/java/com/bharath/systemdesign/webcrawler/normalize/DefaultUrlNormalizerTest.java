package com.bharath.systemdesign.webcrawler.normalize;
import org.junit.jupiter.api.*;
import static org.assertj.core.api.Assertions.*;
class DefaultUrlNormalizerTest {
    private final DefaultUrlNormalizer normalizer=new DefaultUrlNormalizer(new PreservingQueryParameterCanonicalizer());
    @Test void normalizesCanonicalComponentsAndPreservesQuery(){assertThat(normalizer.normalize("HTTP://Example.COM:80/a/../b?q=2&x=1#frag").toString()).isEqualTo("http://example.com/b?q=2&x=1");}
    @Test void suppliesRootPathAndRemovesDefaultHttpsPort(){assertThat(normalizer.normalize("https://EXAMPLE.com:443").toString()).isEqualTo("https://example.com/");}
    @Test void rejectsUnsupportedSchemes(){assertThatThrownBy(()->normalizer.normalize("mailto:a@example.com")).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Invalid URL");}
    @Test void rejectsMissingHost(){assertThatThrownBy(()->normalizer.normalize("https:///path")).isInstanceOf(IllegalArgumentException.class);}
    @Test void configurableCanonicalizerIsApplied(){DefaultUrlNormalizer n=new DefaultUrlNormalizer(q->"a=1&b=2");assertThat(n.normalize("https://example.com?b=2&a=1").getRawQuery()).isEqualTo("a=1&b=2");}
}
