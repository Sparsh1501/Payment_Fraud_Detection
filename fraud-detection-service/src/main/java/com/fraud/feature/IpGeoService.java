package com.fraud.feature;

import org.springframework.stereotype.Service;

/**
 * Lightweight IP -> country resolver.
 *
 * <p>In production this would call a MaxMind/GeoIP database. For a
 * self-contained pipeline we use a deterministic prefix heuristic so the
 * feature is reproducible and testable without external dependencies.</p>
 */
@Service
public class IpGeoService {

    /** Returns an ISO country code derived from the IP, or {@code null} if unknown. */
    public String countryForIp(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return null;
        }
        int firstOctet;
        try {
            firstOctet = Integer.parseInt(ipAddress.split("\\.")[0]);
        } catch (Exception e) {
            return null;
        }
        // Coarse, deterministic mapping of common APNIC/RIPE/ARIN ranges.
        if (firstOctet >= 1 && firstOctet <= 36) {
            return "US";
        }
        if (firstOctet >= 37 && firstOctet <= 95) {
            return "EU";
        }
        if (firstOctet >= 96 && firstOctet <= 126) {
            return "IN";
        }
        if (firstOctet >= 150 && firstOctet <= 223) {
            return "IN";
        }
        return "XX";
    }

    public int ipCountryMismatch(String ipAddress, String billingCountry) {
        if (billingCountry == null) {
            return 0;
        }
        String ipCountry = countryForIp(ipAddress);
        if (ipCountry == null) {
            return 0;
        }
        return ipCountry.equalsIgnoreCase(billingCountry) ? 0 : 1;
    }
}
