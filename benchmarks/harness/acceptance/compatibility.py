"""Narrow evaluator-owned adaptations for legitimate scenario extensions.

In Atom 3.0, feature use cases are concrete vertical-slice services with no gRPC
facade stub double, so no post-restoration compatibility shim is required.
"""


def apply(project, scenario):
    return False
