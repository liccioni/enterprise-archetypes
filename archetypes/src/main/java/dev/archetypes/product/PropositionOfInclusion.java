package dev.archetypes.product;

import java.util.List;
import java.util.Set;

/**
 * A statement about which product types a package instance may contain, tested against its contents (§7.17–7.18,
 * Figure 7.18).
 *
 * <p>The book sets a target package on the proposition and then asks it; here the contents are passed in, since
 * nothing is mutable. Every proposition counts the contents, so several on one set don't add up: use
 * {@link IsSelectionOf} to allow duplicates. A proposition also admits product types into a package: a package type
 * accepts only contents some proposition that applies admits.
 */
public sealed interface PropositionOfInclusion permits IsSubsetOf, IsSelectionOf, ConditionalPropositionOfInclusion {

    /** What the package specification calls this proposition, e.g. IncludeOneMonitor. */
    String name();

    /**
     * Whether {@code contents}, the product types of a package instance's contents with any duplicates, satisfy this
     * proposition.
     */
    boolean isSatisfiedBy(List<ProductIdentifier> contents);

    /**
     * The product types this proposition lets a package with {@code contents} hold: its set's, unless its maximum is
     * zero; a conditional's body's while its condition holds.
     */
    Set<ProductIdentifier> admitted(List<ProductIdentifier> contents);

    /** The product sets this proposition uses, including any inside it, in order and with repeats. */
    List<ProductSet> productSets();
}
