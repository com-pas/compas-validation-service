// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.model;

public enum SclFileType {
    ICD,
    SCD,
    SSD,
    CID,
    IID,
    SED;

    public String extension() {
        return name().toLowerCase();
    }
}
