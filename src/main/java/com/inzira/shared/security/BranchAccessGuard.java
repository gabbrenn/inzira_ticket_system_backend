package com.inzira.shared.security;

import org.springframework.stereotype.Component;

/**
 * Placeholder guard to be expanded with real authentication context.
 * For now, always allows but logs intended checks.
 */
@Component
public class BranchAccessGuard {

    // Later inject SecurityContext to get current user & branch.
    public boolean canManageBranch(Long branchId) {
        // TODO: implement real branch scoping based on authenticated user.
        return true;
    }
}