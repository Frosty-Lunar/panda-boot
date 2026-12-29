package com.panda.common.namespace;

import com.panda.common.namespace.ProductNamespace;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProductNamespaceTest {

    @Test
    void normalizeTrimsAndUppercases() {
        assertEquals("PANDA", ProductNamespace.normalize(" panda "));
        assertEquals("TENANT_A", ProductNamespace.normalize("tenant_a"));
    }

    @Test
    void invalidOrMissingValuesFallBackToDefault() {
        assertEquals(ProductNamespace.DEFAULT, ProductNamespace.normalize(null));
        assertEquals(ProductNamespace.DEFAULT, ProductNamespace.normalize("   "));
        assertEquals(ProductNamespace.DEFAULT, ProductNamespace.normalize("bad name!"));
    }
}
