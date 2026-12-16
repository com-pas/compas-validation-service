// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.rest.resource;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import org.lfenergy.compas.validation.exception.CompasInvalidInputException;
import org.lfenergy.compas.validation.exception.CompasProcessingException;
import org.lfenergy.compas.validation.exception.CompasRuleSyntaxException;
import org.lfenergy.compas.validation.rest.mapper.ValidationMapper;
import org.lfenergy.compas.validation.rest.api.ValidationApi;
import org.lfenergy.compas.validation.rest.api.dto.RuleValidationRequest;
import org.lfenergy.compas.validation.rest.api.dto.RuleValidationResponse;
import org.lfenergy.compas.validation.rest.api.dto.ValidationResponse;
import org.lfenergy.compas.validation.rest.api.dto.ValidationRules;
import org.lfenergy.compas.validation.service.XPathValidationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;


@Authenticated
@RequestScoped
public class CompasValidationResource implements ValidationApi {

    private static final Logger LOG = LoggerFactory.getLogger(CompasValidationResource.class);

    @Inject
    XPathValidationService xPathValidationService;

    @Override
    public ValidationResponse validateSclUpload(InputStream sclFileInputStream,
                                                String sclFileExtension,
                                                InputStream rulesFileInputStream,
                                                String rulesJson) {
        var input = ValidationMapper.toInput(
                sclFileInputStream,
                rulesFileInputStream,
                rulesJson,
                sclFileExtension
        );
        var result = xPathValidationService.validate(input);
        return ValidationMapper.toResponse(result);
    }

    @Override
    public ValidationResponse validateSclResource(InputStream sclFileInputStream,
                                                  ValidationRules rules,
                                                  String sclFileExtension) {
        LOG.debug("Received typed SCL resource validation request with {} rules", rules == null ? 0 : rules.size());

        var input = ValidationMapper.toTypedInput(sclFileInputStream, rules, sclFileExtension);
        try {
            var result = xPathValidationService.validate(input);
            return ValidationMapper.toResponse(result);
        } catch (CompasInvalidInputException | CompasRuleSyntaxException e) {
            throw e;
        } catch (RuntimeException e) {
            LOG.error("SCL resource validation failed unexpectedly", e);
            throw new CompasProcessingException("Validation processing failed", e);
        }
    }

    @Override
    public RuleValidationResponse validateValidationRules(RuleValidationRequest ruleValidationRequest) {
        var rules = ruleValidationRequest == null ? null : ruleValidationRequest.getRules();
        LOG.debug("Received rules validation request with {} rules", rules == null ? 0 : rules.size());

        var xPathRules = ValidationMapper.toXPathRules(rules);
        try {
            var ruleSyntaxErrors = xPathValidationService.validateRules(xPathRules);
            var errors = ValidationMapper.toRuleErrors(ruleSyntaxErrors);

            return new RuleValidationResponse().valid(errors.isEmpty()).errors(errors);
        } catch (RuntimeException e) {
            LOG.error("Rules validation failed unexpectedly", e);
            throw new CompasProcessingException("Rules validation processing failed", e);
        }
    }
}
