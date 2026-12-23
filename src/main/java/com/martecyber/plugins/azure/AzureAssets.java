package com.martecyber.plugins.azure;

/** Keys of the asset types and relationships this plugin declares, for plugins that depend on it. */
public final class AzureAssets {

    public static final String SUBSCRIPTION   = "azure_subscription";
    public static final String RESOURCE_GROUP = "azure_resource_group";
    public static final String RESOURCE       = "azure_resource";
    public static final String IDENTITY       = "azure_identity";

    public static final String TENANT_SUBSCRIPTION   = "azure_tenant_subscription";
    public static final String SUBSCRIPTION_GROUP    = "azure_subscription_group";
    public static final String SUBSCRIPTION_RESOURCE = "azure_subscription_resource";
    public static final String GROUP_RESOURCE        = "azure_group_resource";
    public static final String RESOURCE_CHILD        = "azure_resource_child";
    public static final String RESOURCE_IDENTITY     = "azure_resource_identity";
    public static final String RESOURCE_DOMAIN       = "azure_resource_domain";
    public static final String RESOURCE_IP           = "azure_resource_ip";
    public static final String RESOURCE_WEBAPP       = "azure_resource_webapp";
    public static final String RESOURCE_NETWORK      = "azure_resource_network";
    public static final String ROLE_ASSIGNMENT       = "azure_role_assignment";
    public static final String IDENTITY_CREDENTIAL   = "azure_identity_credential";

    private AzureAssets() {}
}
