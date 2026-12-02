package dev.archetypes.rule;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;

class PropositionProperties {

    @Property
    void operatorsMatchJava(@ForAll boolean p, @ForAll boolean q) {
        Proposition a = new Proposition("p", p);
        Proposition b = new Proposition("q", q);
        assertThat(a.and(b).value()).isEqualTo(p && q);
        assertThat(a.or(b).value()).isEqualTo(p || q);
        assertThat(a.xor(b).value()).isEqualTo(p ^ q);
        assertThat(a.not().value()).isEqualTo(!p);
    }

    @Property
    void deMorgan(@ForAll boolean p, @ForAll boolean q) {
        Proposition a = new Proposition("p", p);
        Proposition b = new Proposition("q", q);
        assertThat(a.and(b).not().value()).isEqualTo(a.not().or(b.not()).value());
    }
}
