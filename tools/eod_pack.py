"""Copies the book of Engine of Destruction into run-eod/pack for the 'eod' autotest scenario.

The book is taken as it is: the scenario runs with rysquests.dev.anyItem, so items of mods that are not there only lose their picture;
icons get a vanilla one so that the pictures read. The machines of its "build" tasks keep their real shape and stages, with vanilla
blocks for the pack's own and without what needs the other mods. The pack is only read. Run again to pick up changes (files are
overwritten, never removed):

    python tools/eod_pack.py [path to the kubejs folder]
"""
import json
import os
import re
import sys

here = os.path.dirname(os.path.abspath(__file__))
source = sys.argv[1] if len(sys.argv) > 1 else os.path.join(here, '../../../modpacks/EngineOfDestruction/_work/pack/kubejs')
target = os.path.join(here, '../run-eod/pack')

BLOCKS = ('polished_andesite iron_block copper_block bricks deepslate_tiles smooth_quartz polished_blackstone_bricks prismarine_bricks gold_block '
          'purpur_block mud_bricks red_nether_bricks stone_bricks end_stone_bricks white_concrete orange_concrete light_blue_concrete gray_concrete '
          'cyan_terracotta waxed_oxidized_copper tuff_bricks cut_sandstone lapis_block emerald_block').split()
ICONS = ('gear=clock wheel=clock wind=white_wool casing=polished_andesite port=hopper glass=glass ingot=iron_ingot plate=iron_ingot '
         'steel=iron_ingot coal=coal coke=charcoal water=water_bucket press=piston saw=stonecutter axle=lightning_rod shaft=lightning_rod '
         'reactor=beacon seed=wheat_seeds book=book').split()
chosen = {}


def read(path):
    with open(path, encoding='utf-8') as f:
        return json.load(f)


def write(data, *path):
    file = os.path.join(target, *path)
    os.makedirs(os.path.dirname(file), exist_ok=True)
    with open(file, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(data, f, ensure_ascii=False, indent=1)


def block(name):
    if isinstance(name, list):
        return [block(one) for one in dict.fromkeys(name)]
    if name.startswith('minecraft:'):
        return name
    if 'glass' in name:
        return 'minecraft:glass'
    return 'minecraft:' + chosen.setdefault(name, BLOCKS[len(chosen) % len(BLOCKS)])


def icon(name):
    if name.startswith('minecraft:'):
        return name
    for pair in ICONS:
        word, item = pair.split('=')
        if word in name:
            return 'minecraft:' + item
    return 'minecraft:' + BLOCKS[sum(map(ord, name)) % len(BLOCKS)]


def machine(data):
    out = {key: data[key] for key in ('format', 'name', 'description', 'structure', 'stages') if key in data}
    for stage in out.get('stages', []):
        for part in [stage] + list(stage.get('branches', {}).values()):
            part.pop('effects', None)
    for key, value in list(out['structure']['keys'].items()):
        if 'block' not in value:
            out['structure']['keys'][key] = {'block': 'minecraft:lodestone'}
            continue
        out['structure']['keys'][key] = {k: v for k, v in value.items() if k in ('name', 'stage', 'branch')} | {'block': block(value['block'])}
    return out


built = set()
book = os.path.join(source, 'data/eod/rysquests')
for folder, _, names in os.walk(book):
    for name in names:
        if name.endswith('.json'):
            data = read(os.path.join(folder, name))
            for task in data.get('tasks', []) if isinstance(data, dict) else []:
                if task.get('type') == 'rysquests:build':
                    built.add(task['build'].split(':')[1])
            if isinstance(data, dict) and isinstance(data.get('icon'), str):
                data['icon'] = icon(data['icon'])
            write(data, 'data/eod/rysquests', os.path.relpath(os.path.join(folder, name), book))
for name in sorted(built):
    data = read(os.path.join(source, 'data/eod/rysmachines/machine', name + '.json'))
    if 'wings' in data or 'slots' in data or any('upgrade' in k for k in data['structure']['keys'].values()):
        print('left out:', name)
        continue
    write(machine(data), 'data/eod/rysmachines/machine', name + '.json')
for lang in ('ru_ru', 'en_us'):
    words = {}
    for space in sorted(os.listdir(os.path.join(source, 'assets'))):
        file = os.path.join(source, 'assets', space, 'lang', lang + '.json')
        if os.path.isfile(file):
            words.update(read(file))
    write(words, 'assets/eod/lang', lang + '.json')
write({'pack': {'pack_format': 48, 'description': 'Engine of Destruction, copy for the eod autotest'}}, 'pack.mcmeta')
print('book and', len(built), 'machines in', os.path.normpath(target))
