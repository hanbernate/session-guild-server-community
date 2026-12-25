package io.github.hanbernate.guild.api.validation;

import io.github.hanbernate.guild.api.web.request.NodeReportRequest;
import io.github.hanbernate.guild.api.web.request.WorkspaceDescriptor;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.HashSet;
import java.util.Set;

public class UniqueWorkspaceIdsValidator
        implements ConstraintValidator<UniqueWorkspaceIds, NodeReportRequest> {

    @Override
    public boolean isValid(NodeReportRequest request, ConstraintValidatorContext context) {
        if (request == null || request.getWorkspaces() == null) {
            return true;
        }
        Set<String> seen = new HashSet<>();
        for (WorkspaceDescriptor workspace : request.getWorkspaces()) {
            if (workspace != null && workspace.getId() != null && !seen.add(workspace.getId())) {
                return false;
            }
        }
        return true;
    }
}
