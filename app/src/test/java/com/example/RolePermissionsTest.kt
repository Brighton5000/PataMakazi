package com.example

import com.example.model.AccountStatus
import com.example.model.PaymentPurpose
import com.example.model.Property
import com.example.model.PropertyStatus
import com.example.model.RolePermissions
import com.example.model.TanzaniaData
import com.example.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RolePermissionsTest {

    @Test
    fun newUsersAlwaysDefaultToCustomerExceptVerifiedBootstrapAdmin() {
        assertEquals(
            UserRole.CUSTOMER,
            RolePermissions.defaultRegistrationRole("newuser@example.com", emailVerified = true)
        )
        assertEquals(
            UserRole.CUSTOMER,
            RolePermissions.defaultRegistrationRole(TanzaniaData.ADMIN_EMAIL, emailVerified = false)
        )
        assertEquals(
            UserRole.ADMIN,
            RolePermissions.defaultRegistrationRole(TanzaniaData.ADMIN_EMAIL, emailVerified = true)
        )
        assertEquals(
            UserRole.ADMIN,
            RolePermissions.defaultRegistrationRole("SHAMTEALLY03@GMAIL.COM", emailVerified = true)
        )
    }

    @Test
    fun adminDashboardRequiresBootstrapOrExplicitMarker() {
        assertFalse(RolePermissions.canAccessAdmin(isBootstrapAdmin = false, hasAdminMarker = false))
        assertTrue(RolePermissions.canAccessAdmin(isBootstrapAdmin = true, hasAdminMarker = false))
        assertTrue(RolePermissions.canAccessAdmin(isBootstrapAdmin = false, hasAdminMarker = true))
    }

    @Test
    fun bootstrapAdminCannotBeDowngradedOrSuspended() {
        assertFalse(
            RolePermissions.canChangeTargetRole(
                isActorAdmin = true,
                targetEmail = TanzaniaData.ADMIN_EMAIL,
                newRole = UserRole.CUSTOMER
            )
        )
        assertFalse(
            RolePermissions.canChangeTargetRole(
                isActorAdmin = true,
                targetEmail = TanzaniaData.ADMIN_EMAIL,
                newRole = UserRole.OWNER
            )
        )
        assertTrue(
            RolePermissions.canChangeTargetRole(
                isActorAdmin = true,
                targetEmail = "user@example.com",
                newRole = UserRole.AGENT
            )
        )
        assertFalse(
            RolePermissions.canChangeTargetRole(
                isActorAdmin = false,
                targetEmail = "user@example.com",
                newRole = UserRole.OWNER
            )
        )
        assertFalse(
            RolePermissions.canSuspendTarget(
                isActorAdmin = true,
                targetEmail = TanzaniaData.ADMIN_EMAIL,
                targetRole = UserRole.ADMIN
            )
        )
        assertTrue(
            RolePermissions.canSuspendTarget(
                isActorAdmin = true,
                targetEmail = "user@example.com",
                targetRole = UserRole.OWNER
            )
        )
    }

    @Test
    fun customerOwnerAgentHaveSeparatedPublishingAndPaymentPermissions() {
        assertFalse(RolePermissions.canPublish(UserRole.CUSTOMER))
        assertTrue(RolePermissions.canPublish(UserRole.OWNER))
        assertTrue(RolePermissions.canPublish(UserRole.AGENT))
        assertFalse(RolePermissions.canPublish(UserRole.OWNER, AccountStatus.SUSPENDED))

        assertNull(RolePermissions.ownerRoleForSubmission(UserRole.CUSTOMER))
        assertEquals(UserRole.OWNER, RolePermissions.ownerRoleForSubmission(UserRole.OWNER))
        assertEquals(UserRole.AGENT, RolePermissions.ownerRoleForSubmission(UserRole.AGENT))
        assertEquals(UserRole.ADMIN, RolePermissions.ownerRoleForSubmission(UserRole.ADMIN))

        assertFalse(RolePermissions.canRepresentOwner(UserRole.OWNER))
        assertTrue(RolePermissions.canRepresentOwner(UserRole.AGENT))
        assertTrue(RolePermissions.canRepresentOwner(UserRole.ADMIN))

        assertEquals(
            listOf(PaymentPurpose.RENTAL_PAYMENT),
            RolePermissions.allowedPaymentPurposes(UserRole.CUSTOMER)
        )
        assertEquals(
            PaymentPurpose.entries.toList(),
            RolePermissions.allowedPaymentPurposes(UserRole.OWNER)
        )
        assertEquals(
            PaymentPurpose.entries.toList(),
            RolePermissions.allowedPaymentPurposes(UserRole.AGENT)
        )
        assertTrue(RolePermissions.allowedPaymentPurposes(UserRole.CUSTOMER, AccountStatus.SUSPENDED).isEmpty())
    }

    @Test
    fun propertyEditingEnforcesRoleAndOwnershipIsolation() {
        val ownerListing = Property(
            id = "p1",
            ownerId = "u_owner",
            ownerRole = UserRole.OWNER.name,
            status = PropertyStatus.APPROVED.name
        )
        val agentListing = Property(
            id = "p2",
            ownerId = "u_agent",
            ownerRole = UserRole.AGENT.name,
            status = PropertyStatus.PENDING.name
        )

        assertTrue(
            RolePermissions.canEditProperty("u_owner", UserRole.OWNER, AccountStatus.ACTIVE, isAdmin = false, ownerListing)
        )
        assertFalse(
            RolePermissions.canEditProperty("u_owner", UserRole.AGENT, AccountStatus.ACTIVE, isAdmin = false, ownerListing)
        )
        assertFalse(
            RolePermissions.canEditProperty("u_agent", UserRole.AGENT, AccountStatus.ACTIVE, isAdmin = false, ownerListing)
        )
        assertTrue(
            RolePermissions.canEditProperty("u_agent", UserRole.AGENT, AccountStatus.ACTIVE, isAdmin = false, agentListing)
        )
        assertFalse(
            RolePermissions.canEditProperty("u_customer", UserRole.CUSTOMER, AccountStatus.ACTIVE, isAdmin = false, ownerListing)
        )
        assertFalse(
            RolePermissions.canEditProperty("u_owner", UserRole.OWNER, AccountStatus.SUSPENDED, isAdmin = false, ownerListing)
        )
        assertTrue(
            RolePermissions.canEditProperty("u_admin", UserRole.ADMIN, AccountStatus.ACTIVE, isAdmin = true, ownerListing)
        )
        assertTrue(
            RolePermissions.canEditProperty("u_admin", UserRole.ADMIN, AccountStatus.ACTIVE, isAdmin = true, agentListing)
        )
    }
}
