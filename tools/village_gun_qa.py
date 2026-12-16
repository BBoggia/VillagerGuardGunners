"""Installed village gun checks. Uses a new loopback-only world for every run."""
import hashlib
import json
import re
from pathlib import Path
import shutil
import socket
import subprocess
import time
import uuid
import tomllib
import zipfile

LOADOUTS = {
    'A': ('VggOwner', 'pillagers_gun:pistol', 'pillagers_gun:pistol_ammo', -2),
    'B': ('VggPeer', 'musketmod:musket', 'musketmod:cartridge', 2),
}


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def hashes(directory):
    return {p.name: digest(p) for p in sorted((directory / 'mods').glob('*.jar'))}


def verify_builds(jars, neo, version):
    """Pin these QA fixtures only. The player jars have no upper version check."""
    pins = json.loads(Path(__file__).with_name('village-gun-builds.json').read_text())
    targets = {pin['modId'] for pin in pins}
    found = {}
    for jar in jars:
        with zipfile.ZipFile(jar) as archive:
            path = 'META-INF/' + ('neoforge.mods.toml' if neo else 'mods.toml')
            if path not in archive.namelist():
                continue
            for mod in tomllib.loads(archive.read(path).decode())['mods']:
                key = mod['modId']
                if key not in targets:
                    continue
                if key in found:
                    raise ValueError('Stage only one build of ' + key)
                checksum = digest(jar)
                match = next((p for p in pins if p['modId'] == key and p['sha256'] == checksum), None)
                if not match:
                    raise ValueError('Unverified QA input ' + jar.name)
                found[key] = match['version']
    if found.keys() != targets:
        raise ValueError('Missing QA inputs ' + str(targets - found.keys()))
    if neo and found['pillagers_gun'] == '3.2.2' and int(version.split('.')[-1]) < 249:
        raise ValueError('Pillager’s Gun 3.2.2 requires NeoForge 21.1.249 or newer')
    return found


def run(output, java, libraries, jars, version, clients=False):
    """Called only after the launcher has checked explicit EULA acceptance."""
    neo = version.startswith('21.1.')
    versions = verify_builds(jars, neo, version)
    output = output.resolve()
    output.mkdir(parents=True, exist_ok=False)
    server = output / 'server'
    (server / 'mods').mkdir(parents=True)
    for jar in jars:
        target = server / 'mods' / jar.name
        if target.exists():
            raise ValueError(f'Duplicate file {jar.name}')
        shutil.copy2(jar, target)
    (server / 'libraries').symlink_to(libraries.resolve(), target_is_directory=True)
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    (server / 'eula.txt').write_text('eula=true\n')
    (server / 'server.properties').write_text(
        f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nenforce-secure-profile=false\n'
        'generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1}]}\n'
        'level-seed=67890\nlevel-type=minecraft:flat\ngenerate-structures=false\nview-distance=4\n'
        'simulation-distance=3\nspawn-protection=0\nenable-rcon=false\nmax-players=2\n')
    loader = f'neoforged/neoforge/{version}' if neo else f'minecraftforge/forge/1.20.1-{version}'
    command = [str(java), '-Xmx2G', '-Dvgg.qa.suite=village_guns',
               f'@libraries/net/{loader}/unix_args.txt', 'nogui']
    report = {'loader': version, 'providers': versions, 'sha256': hashes(server), 'passed': False, 'exits': {}}
    active = {}
    games = {server}
    log = output / 'server.log'

    def start(label, args, cwd):
        print('Starting', label, flush=True)
        with (output / (label + '.log')).open('w') as stream:
            active[label] = subprocess.Popen(args, cwd=cwd, stdout=stream, stderr=subprocess.STDOUT,
                                             stdin=subprocess.PIPE, text=True)

    def finish(label):
        code = active[label].wait(timeout=55)
        report['exits'][label] = code
        del active[label]
        if code:
            raise RuntimeError(f'{label} exited {code}')

    def wait(condition, description, seconds=45):
        deadline = time.monotonic() + seconds
        while time.monotonic() < deadline:
            if condition():
                return
            for label, process in active.items():
                if process.poll() is not None:
                    raise RuntimeError(f'{label} exited before {description}')
            time.sleep(0.2)
        raise TimeoutError(description)

    def send(line):
        with (output / 'commands.txt').open('a') as commands:
            print(line, file=commands)
        print(line, file=active['server'].stdin, flush=True)

    def sync(label):
        message = 'VGG_VILLAGE_' + label
        send('say ' + message)
        wait(lambda: message in log.read_text(errors='replace'), label)

    def action(role, name, instruction):
        path = output / (role + '.txt')
        path.with_suffix('.tmp').write_text(name + ' ' + instruction)
        path.with_suffix('.tmp').replace(path)
        print(role, name, flush=True)
        if instruction != 'exit':
            marker = output / (role + '-' + name + '.done')
            wait(marker.exists, marker.name, 150 if instruction == 'ready' else 25)

    def stop_clients(labels):
        for label in labels:
            action(label[0], 'quit', 'exit')
        for label in labels:
            finish(label)

    try:
        if clients:
            prepare_client = client_launcher(java, version, port)
        start('server', command, server)
        wait(lambda: 'Done (' in log.read_text(errors='replace'), 'server startup', 150)
        for line in ('gamerule doMobSpawning false', 'gamerule doDaylightCycle false',
                     'gamerule spawnRadius 0', 'time set noon', 'weather clear',
                     'forceload add -16 -16 16 16', 'setworldspawn 0 81 3'):
            send(line)
        sync('WORLD')
        time.sleep(2)
        send('fill -16 80 -16 16 80 16 minecraft:stone')
        count = 'count:3' if neo else 'Count:3b'
        for role, (_, _, ammo, x) in LOADOUTS.items():
            send(f'summon guardvillagers:guard {x} 81 0 ' + '{Tags:["qa' + role + '"],NoAI:1b,'
                 'PersistenceRequired:1b,"villagerguardgunners:ammo_inventory":{Size:3,Items:['
                 '{Slot:0b,id:"' + ammo + '",' + count + '}]}}')
        sync('PLACED')
        time.sleep(1)
        for role, (_, gun, _, _) in LOADOUTS.items():
            guard = f'@e[tag=qa{role},limit=1]'
            send(f'item replace entity {guard} weapon.mainhand with {gun}')
            send(f'item replace entity {guard} weapon.offhand with minecraft:air')
            send(f'attribute {guard} minecraft:generic.movement_speed base set 0')
            send(f'data merge entity {guard} {{PersistenceRequired:1b,NoAI:0b}}')
            send(f'data get entity {guard} HandItems[0]')
            send(f'vgg inspect {guard}')
        sync('EQUIPPED')
        lines = log.read_text(errors='replace').split('VGG_VILLAGE_PLACED')[-1]
        for _, gun, _, _ in LOADOUTS.values():
            if (f'"{gun}"' not in lines or lines.count('Guard control') != 2
                    or f'Primary ammo: status=READY, gun={gun},' not in lines
                    or lines.count('combat=VGG') != 2 or lines.count('supplies=VGG') != 2):
                raise RuntimeError('Missing guard or item ' + gun)
        if clients:
            def launch(label, integrated=False):
                role = label[0]
                directory = output / label
                game = directory / 'client'
                games.add(game)
                game.mkdir(parents=True)
                shutil.copytree(server / 'mods', game / 'mods')
                (game / 'config').mkdir()
                model = 'true' if role == 'B' else 'false'
                (game / 'config/guardvillagers-client.toml').write_text(
                    f'"Have guards use the steve model?" = {model}\n')
                (game / 'options.txt').write_text(
                    'renderDistance:4\nsimulationDistance:5\nmaxFps:30\npauseOnLostFocus:false\n'
                    'onboardAccessibility:false\nguiScale:2\ntutorialStep:none\nsoundCategory_music:0.0\nsoundCategory_master:0.0001\n')
                if integrated:
                    shutil.copytree(server / 'world', game / 'saves/VillageQA')
                args = prepare_client(directory, role)
                args[1:1] = ['-Dvgg.qa.suite=village_guns', '-Dvgg.village.role=' + role,
                             '-Dvgg.village.results=' + str(output)]
                if integrated:
                    args += ['--quickPlaySingleplayer', 'VillageQA']
                else:
                    args.insert(1, f'-Dvgg.village.address=127.0.0.1:{port}')
                (output / (role + '.txt')).unlink(missing_ok=True)
                start(label, args, game)

            def menus(label, repeat=False):
                role = label[0]
                player, gun, ammo, x = LOADOUTS[role]
                action(role, label + 'ready', 'ready')
                send(f'tp {player} {x} 81 2.6 180 0')
                send(f'effect give {player} minecraft:hero_of_the_village 120 0 true')
                send(f'clear {player}')
                sync(label + 'JOIN')
                action(role, label + 'model', 'view ' + gun)
                action(role, label + 'open', 'open ' + gun)
                if not repeat:
                    action(role, label + 'change', f'order {gun} {ammo}')
                action(role, label + 'sync', f'check {gun} {ammo}')
                action(role, label + 'close', 'close')

            for role in LOADOUTS:
                launch(role)
                menus(role)
            stop_clients(['A'])
            launch('Again')
            menus('Again', repeat=True)
            for role, (player, gun, ammo, x) in LOADOUTS.items():
                send(f'tp {player} {x} 81 3 0 0')
                if role == 'A':
                    data = ('[minecraft:custom_data={GunData:{LoadedAmmo:5}}]' if neo else
                            '{ammo:5,Charged:1b,ChargedProjectiles:[{id:"pillagers_gun:pistol_ammo",Count:1b}]}')
                else:
                    data = '[musketmod:loaded=true]' if neo else '{loaded:1b}'
                send(f'item replace entity {player} weapon.mainhand with {gun}{data}')
                sync('PLAYER' + role)
                time.sleep(0.8)
                action(role, 'fire', 'use ' + gun)
                time.sleep(1)
                action(role, 'finish', 'release')
                time.sleep(0.6)
                send(f'data get entity {player} SelectedItem')
                sync('USED' + role)
                selected = log.read_text(errors='replace').split('VGG_VILLAGE_PLAYER' + role)[-1]
                report['item' + role] = [s for s in selected.splitlines() if 'has the following entity data' in s]
                send(f'clear {player}')
            # Confirm both clients saw each player action exactly once before guard combat.
            for label in ('Again', 'B'):
                audio = (output / (label + '.log')).read_text(errors='replace')
                for sound in ('pillagers_gun:pistol_fire', 'musketmod:musket_fire'):
                    if len(re.findall(r'VGG_AUDIO [0-9]+ ' + sound + r'\b', audio)) != 1:
                        raise RuntimeError(f'{label} unexpected player sound count for {sound}')
            for role, field in [('A', 'LoadedAmmo: 4' if neo else 'ammo: 4'),
                                ('B', 'minecraft:damage": 1' if neo else 'Damage: 1')]:
                if len(report['item' + role]) != 1 or field not in report['item' + role][0]:
                    raise RuntimeError(f'Unexpected player item after action {role}')

            send('time set midnight')
            for player, _, _, x in LOADOUTS.values():
                send(f'tp {player} {x + (2 if x > 0 else -2)} 81 2 0 0')
            send('summon zombie 0 81 9 {Tags:["qaTarget"],NoAI:1b,PersistenceRequired:1b,Health:500f}')
            for index in range(4):
                for role, (_, gun, _, _) in LOADOUTS.items():
                    action(role, f'combat{index}', 'view ' + gun)
            send('kill @e[tag=qaTarget]')
            time.sleep(1)
            sync('AFTER_COMBAT')
            for role in LOADOUTS:
                send(f'vgg inspect @e[tag=qa{role},limit=1]')
            sync('INSPECTED')
            combat = log.read_text(errors='replace').split('VGG_VILLAGE_AFTER_COMBAT')[-1]
            for gun, sound in [('pillagers_gun:pistol', 'pillagers_gun:pistol_fire'),
                               ('musketmod:musket', 'musketmod:musket_fire')]:
                shots = re.search(r'Managed weapon: ' + gun + r',.*roundsFired=(\d+)', combat)
                if not shots or int(shots[1]) < 1:
                    raise RuntimeError(f'No managed action for {gun}')
                report[gun] = int(shots[1])
                for label in ('Again', 'B'):
                    audio = (output / (label + '.log')).read_text(errors='replace')
                    if len(re.findall(r'VGG_AUDIO [0-9]+ ' + sound + r'\b', audio)) != 1 + report[gun]:
                        raise RuntimeError(f'{label} unexpected guard sound count for {gun}')
            stop_clients(['Again', 'B'])
        else:
            # Save before either guard has used the item. Leave A's item untagged.
            worn = ('[minecraft:damage=249,musketmod:loaded=true]' if neo else '{Damage:249,loaded:1b}')
            send('item replace entity @e[tag=qaB,limit=1] weapon.mainhand with musketmod:musket' + worn)
            send('fill 0 81 -14 0 86 14 minecraft:stone')
            send('time set midnight')
        send('save-all flush')
        sync('SAVED')
        send('stop')
        finish('server')
        if clients:
            launch('Alocal', integrated=True)
            action('A', 'local', 'ready')
            for role, (_, gun, _, _) in LOADOUTS.items():
                action('A', 'local' + role, 'view ' + gun)
            stop_clients(['Alocal'])
        else:
            # Guard Villagers reloads the hand and inventory separately. Only a second
            # restart proves that changes to the live stack reached the saved hand.
            for stage in ('used', 'reloaded'):
                previous = 'initial' if stage == 'used' else 'used'
                log.replace(output / f'server-{previous}.log')
                report['exits'][previous] = report['exits'].pop('server')
                start('server', command, server)
                wait(lambda: 'Done (' in log.read_text(errors='replace'), 'server restart', 150)
                time.sleep(2)
                if stage == 'used':
                    for role in LOADOUTS:
                        send(f'execute at @e[tag=qa{role},limit=1] run summon zombie ~ ~ ~8 '
                             '{Tags:["qaTarget"],NoAI:1b,PersistenceRequired:1b}')
                    sync('TARGETS')
                    time.sleep(6)
                    send('kill @e[tag=qaTarget]')
                    time.sleep(3)
                sync('SNAPSHOT')
                for role in LOADOUTS:
                    send(f'data get entity @e[tag=qa{role},limit=1] HandItems[0]')
                    send(f'vgg inspect @e[tag=qa{role},limit=1]')
                sync('INSPECTED')
                snapshot = log.read_text(errors='replace').split('VGG_VILLAGE_SNAPSHOT')[-1]
                hands = re.findall(r'Guard has the following entity data: (.*)', snapshot)
                remaining = re.search(r'Primary ammo: status=READY, gun=pillagers_gun:pistol,'
                                      r'.*magazine=([1-7])/8,.*reserve=16 \(PHYSICAL\)', snapshot)
                if not remaining or len(hands) != 2 or 'pillagers_gun:pistol' not in hands[0]:
                    raise RuntimeError(f'{stage} expected a partially used pistol and two refills')
                if hands[1] != '{}' or 'Primary ammo: status=NO_GUN, gun=none,' not in snapshot:
                    raise RuntimeError(f'{stage} expected an empty hand after the musket broke')
                report[stage] = int(remaining[1])
                send('save-all flush')
                sync('SAVED')
                send('stop')
                finish('server')
            if report['used'] != report['reloaded']:
                raise RuntimeError('Reloading changed the guard’s remaining ammo')
        if any(hashes(game) != report['sha256'] for game in games):
            raise RuntimeError('Installed jars changed during the run')
        report['passed'] = True
    finally:
        for process in active.values():
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=15)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait()
        (output / 'result.json').write_text(json.dumps(report, indent=2) + '\n')

def client_launcher(java, version, port):
    import run_neoforge_multiplayer_qa as qa
    qa.PROPS['neo_version'] = version
    qa.RUNTIME = qa.RUNTIME.with_name(qa.RUNTIME.name + '-' + version.split('.')[-1])
    marker = qa.RUNTIME / '.vgg-multiplayer-runtime'
    if qa.RUNTIME.exists() and not marker.exists():
        raise ValueError('Unowned runtime')
    qa.RUNTIME.mkdir(parents=True, exist_ok=True)
    marker.touch()
    qa.RESULTS.mkdir(parents=True, exist_ok=True)
    base, neo, paths = qa.prepare(str(java))

    def command(directory, role):
        args = qa.client_command(str(java), base, neo, paths, role, port)
        args[args.index('--gameDir') + 1] = str(directory / 'client')
        args[args.index('--uuid') + 1] = uuid.uuid3(uuid.NAMESPACE_DNS, LOADOUTS[role][0]).hex
        return [arg for arg in args if not arg.startswith('-Dvgg.multiplayer.')]

    return command
