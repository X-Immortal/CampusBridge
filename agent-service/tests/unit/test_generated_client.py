from importlib import import_module
from pkgutil import walk_packages

from campusbridge_agent.clients import generated


def test_every_generated_client_module_imports():
    for module in walk_packages(generated.__path__, generated.__name__ + "."):
        import_module(module.name)
