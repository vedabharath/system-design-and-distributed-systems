package com.bharath.systemdesign.webcrawler.normalize;
import org.springframework.stereotype.Component;
@Component
public class PreservingQueryParameterCanonicalizer implements QueryParameterCanonicalizer {
    @Override public String canonicalize(String rawQuery) { return rawQuery; }
}
