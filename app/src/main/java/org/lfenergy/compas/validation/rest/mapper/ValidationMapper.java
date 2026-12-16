// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.rest.mapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.lfenergy.compas.validation.exception.CompasInvalidInputException;
import org.lfenergy.compas.validation.model.SclFileType;
import org.lfenergy.compas.validation.model.TypedValidationInput;
import org.lfenergy.compas.validation.model.ValidationInput;
import org.lfenergy.compas.validation.model.ValidationResult;
import org.lfenergy.compas.validation.rest.api.dto.RuleValidationError;
import org.lfenergy.compas.validation.rest.api.dto.ValidationError;
import org.lfenergy.compas.validation.rest.api.dto.ValidationResponse;
import org.lfenergy.compas.validation.rest.api.dto.ValidationRule;
import org.lfenergy.compas.validation.xpath.RuleSyntaxError;
import org.lfenergy.compas.validation.xpath.XPathRule;

public class ValidationMapper {

    private ValidationMapper() {
    }


    public static ValidationInput toInput(InputStream sclFileInputStream,
                                          InputStream rulesFileInputStream,
                                          String rules,
                                          String sclFileExtension) {
        try (InputStream sclIn = sclFileInputStream;
             InputStream rulesIn = rulesFileInputStream) {

            SclFileType fileType = sclFileExtension != null ? SclFileType.valueOf(sclFileExtension) : SclFileType.SCD;
            String sclContent = new String(sclIn.readAllBytes());
            String rulesContent = rulesIn != null ? new String(rulesIn.readAllBytes()) : rules;

            return new ValidationInput(
                    sclContent,
                    rulesContent,
                    fileType
            );
        } catch (IllegalArgumentException | IOException e) {
            throw new CompasInvalidInputException("Invalid validation type or file extension.");
        } catch (NullPointerException e) {
            throw new CompasInvalidInputException("SCL file is required for validation.");
        }
    }

    public static TypedValidationInput toTypedInput(InputStream sclFileInputStream,
                                                    List<ValidationRule> rules,
                                                    String sclFileExtension) {
        if (sclFileInputStream == null) {
            throw new CompasInvalidInputException("SCL file is required for validation.");
        }

        try (InputStream sclIn = sclFileInputStream) {
            var fileType = sclFileExtension != null ? SclFileType.valueOf(sclFileExtension) : SclFileType.SCD;
            var xPathRules = toXPathRules(rules);

            return new TypedValidationInput(new String(sclIn.readAllBytes()), xPathRules, fileType);
        } catch (IllegalArgumentException e) {
            throw new CompasInvalidInputException("Invalid validation type or file extension.");
        } catch (IOException e) {
            throw new CompasInvalidInputException("Unable to read sclFile.");
        }
    }

    public static List<XPathRule> toXPathRules(List<ValidationRule> rules) {
        if (rules == null || rules.isEmpty()) {
            throw new CompasInvalidInputException("rules must contain at least one rule");
        }

        var xPathRules = new ArrayList<XPathRule>(rules.size());
        for (int i = 0; i < rules.size(); i++) {
            var rule = rules.get(i);
            if (rule == null) {
                throw new CompasInvalidInputException("rules[" + i + "] must not be null");
            }
            if (rule.getType() == null) {
                throw new CompasInvalidInputException("rules[" + i + "].type must not be null");
            }
            if (rule.getContext() == null || rule.getContext().isBlank()) {
                throw new CompasInvalidInputException("rules[" + i + "].context must not be blank");
            }
            if (rule.getAssert() == null || rule.getAssert().isBlank()) {
                throw new CompasInvalidInputException("rules[" + i + "].assert must not be blank");
            }

            // Future rule types (e.g. OCL) get their own case once supported
            xPathRules.add(switch (rule.getType()) {
                case XPATH -> new XPathRule(rule.getContext(), rule.getAssert());
            });
        }

        return xPathRules;
    }

    public static List<RuleValidationError> toRuleErrors(List<RuleSyntaxError> errors) {
        return errors.stream()
                .map(error -> new RuleValidationError()
                        .ruleIndex(error.getRuleIndex())
                        .field(switch (error.getField()) {
                            case CONTEXT -> RuleValidationError.FieldEnum.CONTEXT;
                            case ASSERT -> RuleValidationError.FieldEnum.ASSERT;
                        })
                        .code(RuleValidationError.CodeEnum.INVALID_XPATH)
                        .message(error.getMessage()))
                .toList();
    }

    public static ValidationResponse toResponse(ValidationResult result) {
        var errors = result.getErrors().stream()
                .map(ValidationMapper::toErrorResponse)
                .toList();

        var response = new ValidationResponse();
        response.setErrors(errors);
        response.setValid(result.isValid());
        return response;
    }

    private static ValidationError toErrorResponse(org.lfenergy.compas.validation.model.ValidationError error) {
        var dto = new ValidationError();
        dto.setRuleName(error.getRuleName());
        dto.setMessage(error.getMessage());
        dto.setXpath(error.getXpath());
        if (error.getSeverity() != null) {
            try {
                dto.setSeverity(ValidationError.SeverityEnum.fromValue(error.getSeverity()));
            } catch (IllegalArgumentException ignored) {
                dto.setSeverity(ValidationError.SeverityEnum.ERROR);
            }
        }
        dto.setLineNumber(error.getLineNumber());
        return dto;
    }
}
