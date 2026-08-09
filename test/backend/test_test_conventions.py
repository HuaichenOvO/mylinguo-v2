"""强制执行后端测试文件的中文模块说明约定。"""

import ast
from pathlib import Path


TEST_DIRECTORY = Path(__file__).resolve().parent


def test_all_backend_test_python_files_have_module_docstrings() -> None:
    invalid_docstrings = []

    for test_file in sorted(TEST_DIRECTORY.glob("*.py")):
        module = ast.parse(test_file.read_text(encoding="utf-8"))
        docstring = ast.get_docstring(module)
        contains_chinese = docstring and any(
            "\u4e00" <= character <= "\u9fff" for character in docstring
        )
        if not contains_chinese:
            invalid_docstrings.append(test_file.name)

    assert not invalid_docstrings, (
        "以下后端测试文件缺少中文模块说明："
        + ", ".join(invalid_docstrings)
    )
