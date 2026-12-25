package io.github.hanbernate.guild.api.validation;

import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValidAvailableNodesBomValidator
        implements ConstraintValidator<ValidAvailableNodesBom, Bom> {

    @Override
    public boolean isValid(Bom bom, ConstraintValidatorContext context) {
        if (bom == null) {
            return true;
        }
        if (bom.isEmpty()) {
            return false;
        }
        BomOrValue nodes = bom.get("nodes");
        return nodes != null && nodes.bom() != null;
    }
}
