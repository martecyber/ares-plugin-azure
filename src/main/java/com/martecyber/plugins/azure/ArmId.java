package com.martecyber.plugins.azure;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * An Azure Resource Manager id. Azure compares ids ignoring case, so {@link #identifier()} is
 * lowercased; {@link #name()} and {@link #resourceType()} keep the casing they came with.
 */
public record ArmId(String value) {

    /** The ARM id in {@code text}, or null if it isn't one inside a subscription. */
    public static ArmId parse(String text) {
        if (text == null) return null;
        String v = text.trim();
        while (v.endsWith("/")) v = v.substring(0, v.length() - 1);
        String[] s = v.split("/");
        boolean valid = s.length >= 3 && s[0].isEmpty() && "subscriptions".equalsIgnoreCase(s[1]) && !s[2].isEmpty();
        return valid ? new ArmId(v) : null;
    }

    public String identifier() {
        return value.toLowerCase(Locale.ROOT);
    }

    public String name() {
        return value.substring(value.lastIndexOf('/') + 1);
    }

    public String type() {
        String[] s = value.split("/");
        if (s.length == 3) return AzureAssets.SUBSCRIPTION;
        if (s.length == 5 && "resourceGroups".equalsIgnoreCase(s[3])) return AzureAssets.RESOURCE_GROUP;
        return AzureAssets.RESOURCE;
    }

    /** {@code Microsoft.Sql/servers/databases} for a database; null outside a provider. */
    public String resourceType() {
        int i = lastProvider();
        if (i < 0) return null;
        String[] s = value.substring(i + "/providers/".length()).split("/");
        List<String> parts = new ArrayList<>();
        parts.add(s[0]);
        for (int j = 1; j < s.length; j += 2) parts.add(s[j]);
        return String.join("/", parts);
    }

    /** What contains this: the parent resource, the resource group or the subscription. Null for
     *  a subscription itself. */
    public ArmId parent() {
        String[] s = value.split("/");
        if (s.length <= 3) return null;
        int provider = lastProvider();
        if (provider >= 0) {
            String[] tail = value.substring(provider + "/providers/".length()).split("/");
            // namespace/type/name is a top resource of that provider; more pairs are children
            if (tail.length > 3) return parse(value.substring(0, value.lastIndexOf('/', value.lastIndexOf('/') - 1)));
            return parse(value.substring(0, provider));
        }
        return parse(value.substring(0, value.lastIndexOf('/', value.lastIndexOf('/') - 1)));
    }

    private int lastProvider() {
        return value.toLowerCase(Locale.ROOT).lastIndexOf("/providers/");
    }
}
