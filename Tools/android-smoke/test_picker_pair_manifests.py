import unittest
from check_picker_pair_manifests import ANDROID, RUNNER, verify

TARGET = "me.yumigram.fixture.web.pickerqa"


def xmltree(package, target=None, runner=RUNNER, flag=None):
    text = f'  E: manifest (line=1)\n    A: package="{package}" (Raw: "{package}")\n'
    if target is not None:
        text += (f'      E: instrumentation (line=2)\n        A: {ANDROID}name(0x01010003)="{runner}"\n'
                 f'        A: {ANDROID}targetPackage(0x01010021)="{target}"\n')
    text += '      E: application (line=3)\n'
    if flag is not None:
        text += f'        A: {ANDROID}use32bitAbi(0x01010494)={flag}\n'
    return text


class PickerManifests(unittest.TestCase):
    def test_expected_signed_pair_shape(self):
        values = verify(xmltree(TARGET), xmltree(TARGET + '.test', TARGET), TARGET)
        self.assertEqual([role for role, _pkg, _flags in values], ['target', 'runner'])
        self.assertEqual(values[1][2]['use32bitAbi'], 'default')

    def test_missing_wrong_and_duplicate_instrumentation(self):
        for tree in (xmltree(TARGET + '.test'), xmltree(TARGET + '.test', TARGET + '.other'),
                     xmltree(TARGET + '.test', TARGET, 'fixture.runner.Other'),
                     xmltree(TARGET + '.test', TARGET) +
                     xmltree(TARGET + '.test', TARGET).splitlines(keepends=True)[2] +
                     f'        A: {ANDROID}name(0x01010003)="{RUNNER}"\n'):
            with self.subTest(tree=tree), self.assertRaisesRegex(ValueError, 'instrumentation'):
                verify(xmltree(TARGET), tree, TARGET)

    def test_swapped_or_nonisolated_package(self):
        with self.assertRaisesRegex(ValueError, 'metadata'):
            verify(xmltree(TARGET + '.test', TARGET), xmltree(TARGET), TARGET)
        with self.assertRaisesRegex(ValueError, 'isolated target'):
            verify(xmltree('me.yumigram.app'), xmltree('me.yumigram.app.test'), 'me.yumigram.app')

    def test_forced_32_bit_runner_rejected(self):
        with self.assertRaisesRegex(ValueError, '32-bit'):
            verify(xmltree(TARGET), xmltree(TARGET + '.test', TARGET, flag='(type 0x12)0xffffffff'), TARGET)

    def test_manifest_read_error_fails_closed(self):
        with self.assertRaisesRegex(ValueError, 'manifest'):
            verify('invalid dump', xmltree(TARGET + '.test', TARGET), TARGET)


if __name__ == '__main__':
    unittest.main()
