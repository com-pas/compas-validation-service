// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.model;

import org.lfenergy.compas.validation.xpath.XPathRule;

import java.util.List;

public class TypedValidationInput {

    private final String sclContent;
    private final List<XPathRule> rules;
    private final SclFileType fileType;

    public TypedValidationInput(String sclContent, List<XPathRule> rules, SclFileType fileType) {
        this.sclContent = sclContent;
        this.rules = rules;
        this.fileType = fileType;
    }

    public String getSclContent() {
        return sclContent;
    }

    public List<XPathRule> getRules() {
        return rules;
    }

    public SclFileType getFileType() {
        return fileType;
    }
}
