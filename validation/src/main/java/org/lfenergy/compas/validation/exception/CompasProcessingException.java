// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.exception;

public class CompasProcessingException extends RuntimeException {
    public CompasProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
