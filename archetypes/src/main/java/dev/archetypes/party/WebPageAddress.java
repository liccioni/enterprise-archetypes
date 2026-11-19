package dev.archetypes.party;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.ValidityPeriod;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Objects;

/**
 * The address of a web page (§4.10.4).
 *
 * @param url an absolute URL with a host
 * @param validity when the address applies
 */
public record WebPageAddress(String url, ValidityPeriod validity) implements Address {

    public WebPageAddress {
        Preconditions.requireNonBlank(url, "url");
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("url is not a valid URL: " + url, e);
        }
        if (!uri.isAbsolute() || uri.getHost() == null) {
            throw new IllegalArgumentException("url must be absolute with a host: " + url);
        }
        Objects.requireNonNull(validity, "validity");
    }

    /** An address valid always. */
    public WebPageAddress(String url) {
        this(url, ValidityPeriod.ALWAYS);
    }

    @Override
    public String address() {
        return url;
    }
}
