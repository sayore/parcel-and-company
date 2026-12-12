package com.parcelco.logistics;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** An address carried by a package. Legacy station targets do not have a postal address. */
public record PostalAddress(String city, Kind kind, UUID recipientId, String name) {
    private static final String PREFIX = "city:";
    private static final int CITY_LENGTH = 24;
    private static final int NAME_LENGTH = 25;

    public enum Kind {
        CITY, PLAYER, VILLAGER
    }

    public PostalAddress {
        city = cityKey(city);
        if (city.isEmpty() || (kind == Kind.CITY) != (recipientId == null)) {
            throw new IllegalArgumentException("Invalid postal address");
        }
        name = name.length() <= NAME_LENGTH ? name : name.substring(0, NAME_LENGTH);
    }

    public static String cityKey(String value) {
        String key = value.toLowerCase(Locale.ROOT);
        return key.length() <= CITY_LENGTH && key.matches("[a-z0-9][a-z0-9_-]*") ? key : "";
    }

    public String encodedCity() {
        return PREFIX + city;
    }

    public String encodedRecipient() {
        return switch (kind) {
            case CITY -> "";
            case PLAYER -> "P" + recipientId + "|" + name;
            case VILLAGER -> "V" + recipientId + "|" + name;
        };
    }

    public static Optional<PostalAddress> decode(String destination, String recipient) {
        if (!destination.startsWith(PREFIX)) return Optional.empty();
        String city = destination.substring(PREFIX.length());
        try {
            if (recipient.isEmpty()) return Optional.of(new PostalAddress(city, Kind.CITY, null, ""));
            if (recipient.length() < 38 || recipient.charAt(37) != '|') return Optional.empty();
            Kind kind = switch (recipient.charAt(0)) {
                case 'P' -> Kind.PLAYER;
                case 'V' -> Kind.VILLAGER;
                default -> throw new IllegalArgumentException("Unknown recipient kind");
            };
            return Optional.of(new PostalAddress(city, kind, UUID.fromString(recipient.substring(1, 37)),
                    recipient.substring(38)));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    public static boolean isPostalDestination(String destination) {
        return destination.startsWith(PREFIX);
    }
}
