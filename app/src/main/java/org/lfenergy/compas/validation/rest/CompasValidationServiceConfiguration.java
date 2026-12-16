// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.rest;

import io.quarkus.runtime.annotations.RegisterForReflection;
import org.lfenergy.compas.validation.xpath.XPathRule;

/**
 * Native-image reflection metadata for classes that are loaded reflectively
 * at runtime (Class.forName / newInstance / Jackson databind) and therefore
 * invisible to the native-image static analyzer.
 *
 * IMPORTANT: keep registrations as narrow as possible per class.
 *   - Reflective instantiation only  -> constructors only (methods=false, fields=false)
 *   - Jackson (de)serialization      -> methods=true (default) so getters/setters are visible
 */
@RegisterForReflection(targets = { XPathRule.class })
public final class CompasValidationServiceConfiguration {

    private CompasValidationServiceConfiguration() {
    }

    /**
     * xmlresolver's catalog loader — instantiated by Saxon via
     * {@code Class.forName(...).newInstance()}. Constructors only; registering
     * methods pulls in optional Jing types that are not on the classpath.
     */
    @RegisterForReflection(
            classNames = { "org.xmlresolver.loaders.XmlLoader" },
            methods = false,
            fields = false
    )
    static final class XmlLoaderReflection {
    }
}
