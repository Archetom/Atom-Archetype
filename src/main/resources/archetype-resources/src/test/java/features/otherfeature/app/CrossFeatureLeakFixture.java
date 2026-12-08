package ${package}.features.otherfeature.app;

import ${package}.features.archfixture.adapter.PublicAdapterFixture;
import ${package}.features.archfixture.domain.DomainRuleFixtures;

/**
 * Cross-feature violation fixture in {@code target/test-classes}.
 */
public class CrossFeatureLeakFixture {
    PublicAdapterFixture otherAdapter;
    DomainRuleFixtures.ScopedRepository otherRepository;
}
