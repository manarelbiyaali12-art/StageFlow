package dev.stageflow.demo;

import java.util.Collection;

/** Test helper: exposes the package-private demo CV generator to tests in other packages. */
public final class DemoPdfAccess {

    private DemoPdfAccess() { }

    public static byte[] demoPdf(String name, String headline, String university, String degree, String city, Collection<String> skills) {
        return DemoDataSeeder.demoPdf(name, headline, university, degree, city, skills);
    }
}
