// Builds the train tracks: the models, names and drops of every kind of track, and the
// textures of the powered track's third rail, of the bolts of slab track and of the ballast.
//
//     node model_tools/TrackModelBuilder.js          (run from the AshenRail folder)
//
// There is a train track and a powered train track for each sleeper material in the list
// below ("the materials"). All of them are one drawing:
//
//   - The track is narrow_track.json (drawn in Blockbench) and narrow_track_diagonal.json.
//     Those two are only read here, and the game does not use them itself. Everything in them
//     is copied, except the sleepers: those are given the game's own texture of the material
//     (oak planks, stone, ...) in place of the planks painted for them.
//   - The powered track is that with two things added down its middle:
//       a third rail, which the electric locomotives take their power from: a copper bar with
//       a strip of gold along its top, on a foot, wider than the running rails and as high
//       small lamps on the third rail, dark red on dead track and glowing red on live track
//   - Slab track has no sleepers: its rails are bolted to a slab of stone or concrete that runs
//     on under them (see "slab track"). There is one of each of the stones, and one of each
//     color of concrete. They are materials like the others.
//   - Tracks can cross: two in one block, or a diagonal track over the blocks beside it. Two
//     faces at one height flicker, so each kind of track that can run over another is drawn a
//     hair higher than the last (see "heights"). A block where two tracks cross is drawn as
//     the track that was there, and over it the track laid across it.
//
// After changing the drawing, or anything here, run this again.
//
// It writes, into the mod's resources:
//     models/block/train_track.json, train_track_diagonal.json        the track, with oak sleepers
//     models/block/train_track_crossing.json, ..._diagonal_crossing.json  a track laid across another of its kind
//     models/block/powered_train_track.json, ..._on.json,
//                  ..._diagonal.json, ..._diagonal_on.json            the powered track, dead and live
//     models/block/track/<material>_....json                          those eight again for every other
//                                                                     material: the oak one, other sleepers
//     blockstates/<track>.json                                        which model each track is drawn with
//     models/item/<track>.json                                        the item of each track
//     data/ashenrail/loot_tables/blocks/<track>.json                  each track drops itself
//     lang/en_us.json                                                 the tracks' names (those lines only)
//     textures/block/third_rail.png, third_rail_lamp.png, third_rail_lamp_lit.png
//     models/block/track_lever.json, track_lever_diagonal.json        the switch lever beside a junction
//     textures/block/track_lever.png
//     models/block/track_ballast_<way>.json, textures/block/track_ballast.png   the ballast under a track, for
//                                                                     each way a track runs
//
// To change the shape of the third rail, edit the numbers under "the shape"; to change its
// colours, the ones under "the colours". All sizes are in pixels: a block is 16 of them.

const fs = require("fs");
const path = require("path");
const zlib = require("zlib");

const MOD = path.join(__dirname, "..", "forge-1.20.1-47.4.10-mdk", "src", "main");
const ASSETS = path.join(MOD, "resources", "assets", "ashenrail");
const MODELS = path.join(ASSETS, "models", "block");
const ITEM_MODELS = path.join(ASSETS, "models", "item");
const BLOCKSTATES = path.join(ASSETS, "blockstates");
const TEXTURES = path.join(ASSETS, "textures", "block");
const LANG = path.join(ASSETS, "lang", "en_us.json");
const LOOT = path.join(MOD, "resources", "data", "ashenrail", "loot_tables", "blocks");
const MATERIALS_JAVA = path.join(MOD, "java", "com", "ashenlight", "ashenrail", "TrackMaterial.java");

// ---- the materials ---------------------------------------------------------------------------

// What the sleepers can be made of: what it is called in the files, its name in the game, and
// the game's texture of it. The game's code has the same list, in the same order, in
// TrackMaterial.java; this tool stops if the two differ.
const MATERIALS = [
    ["oak", "Oak", "oak_planks"],
    ["spruce", "Spruce", "spruce_planks"],
    ["birch", "Birch", "birch_planks"],
    ["jungle", "Jungle", "jungle_planks"],
    ["acacia", "Acacia", "acacia_planks"],
    ["dark_oak", "Dark Oak", "dark_oak_planks"],
    ["mangrove", "Mangrove", "mangrove_planks"],
    ["cherry", "Cherry", "cherry_planks"],
    ["bamboo", "Bamboo", "bamboo_planks"],
    ["crimson", "Crimson", "crimson_planks"],
    ["warped", "Warped", "warped_planks"],
    ["stone", "Stone", "stone"],
    ["deepslate", "Deepslate", "deepslate"],
    ["granite", "Granite", "granite"],
    ["diorite", "Diorite", "diorite"],
    ["andesite", "Andesite", "andesite"],
    ["calcite", "Calcite", "calcite"],
    ["tuff", "Tuff", "tuff"],
    ["dripstone", "Dripstone", "dripstone_block"],
    ["blackstone", "Blackstone", "blackstone"],
    ["basalt", "Basalt", "basalt_side"],
    ["end_stone", "End Stone", "end_stone"],
];

// The slabs of slab track: each of the stones above, and concrete in every color.
const COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"];
const inWords = id => id.split("_").map(word => word[0].toUpperCase() + word.slice(1)).join(" ");
MATERIALS.push(...MATERIALS.slice(MATERIALS.findIndex(([id]) => id === "stone")).map(([id, name, texture]) => [id + "_slab", name, texture]));
MATERIALS.push(...COLORS.map(color => [color + "_concrete_slab", inWords(color) + " Concrete", color + "_concrete"]));
MATERIALS.forEach(([id, name, texture], i) => MATERIALS[i] = { id, name, texture: "minecraft:block/" + texture, slab: id.endsWith("_slab") });

// The materials whose models are the whole thing: one with sleepers, one with a slab. Those of the
// others are the same with another texture.
const OAK = MATERIALS[0], SLAB = MATERIALS.find(material => material.slab);
const drawnAs = material => material.slab ? SLAB : OAK;

// What a track is called in the files, and in the game. (Oak was once the only track there
// was, and keeps the names it had then: see TrackMaterial.java.)
function trackId(material, powered) {
    if (material === OAK) return powered ? "powered_train_track" : "narrow_track";
    return material.id.replace(/_slab$/, "") + (powered ? "_powered" : "") + (material.slab ? "_slab_track" : "_train_track");
}

function trackName(material, powered) {
    return material.name + (powered ? " Powered" : "") + (material.slab ? " Slab Track" : " Train Track");
}

// The model a track is drawn with. `which` is "" for straight track and "_diagonal" for track
// from corner to corner, and for powered track either of those with "_on" after it when live.
function modelName(material, powered, which) {
    const oak = (powered ? "powered_train_track" : "train_track") + which;
    return material === OAK ? oak : "track/" + material.id + "_" + oak;
}

// ---- the shape -------------------------------------------------------------------------------

// The third rail runs down the middle of the track (x = 8). The running rails are 3 high, and
// their heads 2 wide; the lowest thing under any locomotive or car is 5 above the ground.
const FOOT = { from: 6.0, to: 10.0, height: 1.0 };      // the foot it stands on
const BAR = { from: 6.5, to: 9.5, height: 3.0 };        // the bar itself, on the foot
const LAMP = { width: 1.0, length: 2.0, height: 0.25 }; // a lamp, on the bar

// Where the lamps are along a block of straight track: over the sleepers. Diagonal track has
// three sleepers to a block instead of two, and its lamps are over those.
const LAMPS_STRAIGHT = [4.0, 12.0];
const LAMPS_DIAGONAL = [0.458, 8.0, 15.542];

// a block of diagonal track is this long, corner to corner, and reaches this far past the block
const DIAGONAL = 16.0 * Math.SQRT2;
const OVERHANG = (DIAGONAL - 16.0) / 2.0;

// A sleeper lies across the track and is longer than a block is wide: from 2 short of the
// block to 2 past it. The game's textures are 16 wide and made to repeat, so a sleeper is
// drawn in two pieces that meet where the texture starts again - under the foot of a running
// rail, at SEAM.
const SLEEPER = { from: -2.0, to: 18.0 };
const SEAM = 2.0;

// ---- heights ---------------------------------------------------------------------------------

// A hair: a thousandth of a block. Where one track runs over another, its rails are a hair or
// more higher than the other's, and its sleepers as much lower (a sleeper drawn higher would
// show through the foot of a rail that runs over it). Which track has which height:
//     0   straight track
//     1   diagonal track (it runs over the corners of the blocks beside it, and so over
//         straight track that it crosses there)
//     2   straight track laid across straight track, in its block
//     3   diagonal track laid across diagonal track, in its block
// Curves are above all of these: see TrackCurveModel.java, which has the same list.
const HAIR = 0.016;
const HEIGHT = { straight: 0, diagonal: 1, straightAcross: 2, diagonalAcross: 3 };

// ---- the colours -----------------------------------------------------------------------------

// The third rail is copper, with a strip of gold along the middle of its top.
const COPPER = [0xC46F51, 0xBF6A4C, 0xC87456];
const GOLD = [0xF2C53D, 0xEDB92F, 0xF7D354];
const BAR_TOP = [COPPER, GOLD, COPPER];                                              // its three pixels across
const BAR_SIDE = [[0xA95C42, 0xA4583E, 0xAE6046], [0x8B4833, 0x86442F, 0x904C36]];   // upper row, lower row
const FOOT_TOP = [0x9C533B, 0x974F38, 0xA1573E];
const FOOT_SIDE = [0x7A3F2D, 0x753B2A, 0x7F4230];

const LAMP_OFF = { top: [0x54140F, 0x4A110D], side: [0x3A0D0A, 0x330B09] };
const LAMP_ON = { top: [0xFF5A3C, 0xFF3B24], side: [0xE22A1A, 0xD32216] };

// ---- textures --------------------------------------------------------------------------------

// The third rail's texture is 32 x 32 pixels; block models measure a texture from 0 to 16
// whatever its size, so one of its pixels is half a unit there.
const SIZE = 32;
const PATCH = {
    barTop: { x: 0, y: 0, w: 3, h: 16 },       // across the bar, along the track
    footTop: { x: 4, y: 0, w: 4, h: 16 },
    barSide: { x: 0, y: 18, w: 16, h: 2 },     // along the track, up the bar
    footSide: { x: 0, y: 21, w: 16, h: 1 },
    barEnd: { x: 18, y: 18, w: 3, h: 2 },
    footEnd: { x: 18, y: 21, w: 4, h: 1 },
};

// a repeatable "random" pick, so the textures are the same every run
function pick(list, a, b, seed) {
    let n = Math.imul(a, 374761393) + Math.imul(b, 668265263) + Math.imul(seed, 1274126177);
    n = Math.imul(n ^ (n >>> 13), 1274126177);
    return list[((n ^ (n >>> 16)) >>> 0) % list.length];
}

function image(size, paint) {
    const pixels = Buffer.alloc(size * size * 4);
    for (let y = 0; y < size; y++) {
        for (let x = 0; x < size; x++) {
            const rgb = paint(x, y);
            pixels.writeUInt32BE(((rgb << 8) | 0xFF) >>> 0, (y * size + x) * 4);
        }
    }
    return pixels;
}

function inside(patch, x, y) {
    return x >= patch.x && x < patch.x + patch.w && y >= patch.y && y < patch.y + patch.h;
}

function thirdRail() {
    return image(SIZE, (x, y) => {
        if (inside(PATCH.barTop, x, y)) return pick(BAR_TOP[x - PATCH.barTop.x], x, y, 1);
        if (inside(PATCH.footTop, x, y)) return pick(FOOT_TOP, x, y, 2);
        if (inside(PATCH.barSide, x, y)) return pick(BAR_SIDE[y - PATCH.barSide.y], x, y, 3);
        if (inside(PATCH.footSide, x, y)) return pick(FOOT_SIDE, x, y, 4);
        if (inside(PATCH.barEnd, x, y)) return pick(BAR_SIDE[y - PATCH.barEnd.y], x, y, 5);
        if (inside(PATCH.footEnd, x, y)) return pick(FOOT_SIDE, x, y, 6);
        // (nothing is drawn from the rest. It is copper too, so that the small copies of the
        // texture the game makes for track far away do not mix another colour into the rail.)
        return BAR_SIDE[0][0];
    });
}

// a lamp's texture: its top in the first rows, its sides in the rest
function lamp(colours) {
    return image(16, (x, y) => y < 4 ? pick(colours.top, x, y, 7) : pick(colours.side, x, y, 8));
}

// a PNG file of 8-bit RGBA pixels
function png(size, pixels) {
    const chunk = (type, data) => {
        const body = Buffer.concat([Buffer.from(type, "ascii"), data]);
        const out = Buffer.alloc(body.length + 8);
        out.writeUInt32BE(data.length, 0);
        body.copy(out, 4);
        out.writeUInt32BE(zlib.crc32(body) >>> 0, body.length + 4);
        return out;
    };
    const header = Buffer.alloc(13);
    header.writeUInt32BE(size, 0);
    header.writeUInt32BE(size, 4);
    header.set([8, 6, 0, 0, 0], 8);   // 8 bits a channel, RGBA

    const rows = Buffer.alloc((size * 4 + 1) * size);
    for (let y = 0; y < size; y++) pixels.copy(rows, y * (size * 4 + 1) + 1, y * size * 4, (y + 1) * size * 4);

    return Buffer.concat([
        Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
        chunk("IHDR", header), chunk("IDAT", zlib.deflateSync(rows, { level: 9 })), chunk("IEND", Buffer.alloc(0)),
    ]);
}

// ---- the track -------------------------------------------------------------------------------

const round = value => Math.round(value * 1000) / 1000;

// A sleeper is whatever in the drawing reaches out past the side of the block.
function isSleeper(element) {
    return element.from[0] < 0 || element.to[0] > 16;
}

// A sleeper of the drawing, as the two pieces it is made of here. The planks' texture has
// four planks one above another: the sleeper's top is one of them, its underside the next,
// and its sides a row of pixels out of the first. Along the sleeper the texture runs the way
// the drawing's did, so oak sleepers look as they were drawn.
function sleeperPieces(element) {
    const [x0, y0, z0] = element.from, [x1, y1, z1] = element.to;
    const short = SEAM - SLEEPER.from, long = SLEEPER.to - SEAM;   // how much texture each piece shows
    if (short > 16 || long > 16) throw new Error("a piece of sleeper is longer than the texture is wide");

    const face = (...uv) => ({ uv, texture: "#sleeper" });
    const end = face(0, 1, round(z1 - z0), 2);
    const piece = (from, to, faces) => {
        const made = { from: [from, y0, z0], to: [to, y1, z1] };
        if (element.rotation) made.rotation = element.rotation;
        made.faces = faces;
        return made;
    };

    return [
        piece(x0, SEAM, {
            north: face(0, 1, short, 2), south: face(16 - short, 1, 16, 2), west: end,
            up: face(short, 4, 0, 0), down: face(short, 4, 0, 8),
        }),
        piece(SEAM, x1, {
            north: face(16 - long, 1, 16, 2), east: end, south: face(0, 1, long, 2),
            up: face(long, 4, 0, 0), down: face(long, 4, 0, 8),
        }),
    ];
}

// the drawing's parts, with its sleepers made over
function trackElements(drawing) {
    const track = JSON.parse(fs.readFileSync(path.join(MODELS, drawing), "utf8"));
    const elements = track.elements.flatMap(element => isSleeper(element) ? sleeperPieces(element) : [element]);
    if (elements.length === track.elements.length) throw new Error(drawing + " has no sleepers in it");
    return { textures: { ...track.textures, sleeper: OAK.texture }, elements };
}

// A track at one of the heights above: everything in it that much higher, apart from what
// stands on the ground, which stands there still, and its sleepers, whose tops are that much
// lower. `short`: its ends are a hair short of the ends of the block as well - for a track laid
// across another, the ends of whose rails would otherwise be in the sides of the other's.
function atHeight(track, height, short) {
    if (height === 0) return track;

    const lift = height * HAIR;
    const up = y => y > 0 ? round(y + lift) : y;

    const elements = track.elements.map(element => {
        const from = [...element.from], to = [...element.to];

        if (Object.values(element.faces).some(face => face.texture === "#sleeper")) {
            to[1] = round(to[1] - lift);
        } else {
            from[1] = up(from[1]);
            to[1] = up(to[1]);
            if (short && from[2] === 0) from[2] = HAIR;
            if (short && to[2] === 16) to[2] = 16 - HAIR;
        }
        return { ...element, from, to };
    });
    return { textures: track.textures, elements };
}

// ---- slab track ------------------------------------------------------------------------------
//
// The rails of the drawing, bolted to a slab that is as wide as the sleepers and as high. Where the
// sleepers would be each rail lies in a dark iron chair, with a clip and a bolt on both sides of it,
// between two low shoulders of the slab. The slabs are a block long each, with a joint between them.

const SLAB_TOP = 0.99, JOINT = { half: 0.25, height: 0.6 };
const CHAIR = { from: -0.6, to: 3.6, height: 1.3, half: 1.75 };                   // (the foot of the rail is 0 to 3)
const CLIPS = [[-0.45, 0.95], [2.05, 3.45]], CLIP = { height: 1.9, half: 0.65 };
const BOLTS = [[-0.2, 0.4], [2.6, 3.2]], BOLT = { height: 2.3, half: 0.3 };
const SHOULDERS = [[-1.9, -0.7], [3.7, 5.5]], SHOULDER = { height: 1.75, half: 2.1 };

// the texture of the iron parts, 16 x 16: a quarter of it each
const IRON = { chair: [0, 0], clip: [8, 0], bolt: [0, 8], joint: [8, 8] };
const IRON_COLORS = {
    chair: [0x2C2B2D, 0x262527, 0x333234, 0x2A292B],
    clip: [0x7E4A33, 0x6E3E2A, 0x8C563C, 0x764530],
    bolt: [0x5A4A44, 0x4E403B, 0x66554E],
    joint: [0x3B3A38, 0x353432, 0x413F3D],
};

function slabIron() {
    return image(16, (x, y) => {
        const part = Object.keys(IRON).find(name => IRON[name][0] === (x & 8) && IRON[name][1] === (y & 8));
        return pick(IRON_COLORS[part], x, y, 21);
    });
}

function slabTrack(drawing, diagonal) {
    const track = JSON.parse(fs.readFileSync(path.join(MODELS, drawing), "utf8"));
    // (the long parts are the rails; the others are the sleepers, and the plates on them)
    const elements = track.elements.filter(element => element.to[2] - element.from[2] > 8);
    if (elements.length !== (diagonal ? 12 : 6)) throw new Error("these are not the rails of " + drawing);

    const box = (x0, y0, z0, x1, y1, z1, faces) => {
        const element = { from: [x0, y0, z0].map(round), to: [x1, y1, z1].map(round) };
        if (diagonal) element.rotation = { angle: 45, axis: "y", origin: [8, 0, 8] };
        element.faces = faces;
        elements.push(element);
    };
    const iron = (part, w, h) => ({ uv: [...IRON[part], round(IRON[part][0] + w), round(IRON[part][1] + h)], texture: "#iron" });
    // one of the iron parts: the whole of it shows, but not what it stands on
    const ironBox = (part, x0, x1, y0, y1, z, half) => {
        const side = iron(part, 2 * half, y1 - y0), end = iron(part, x1 - x0, y1 - y0);
        box(x0, y0, z - half, x1, y1, z + half, { north: end, east: side, south: end, west: side, up: iron(part, x1 - x0, 2 * half) });
    };

    // The slab: the texture lies on it as it does on a block, and goes on past the block's sides. (On
    // diagonal track it goes on from the one half to the other.)
    const halves = diagonal ? [[-OVERHANG, 8, 8], [8, 16 + OVERHANG, -8]] : [[0, 16, 0]];
    for (const [from, to, along] of halves) {
        const z0 = from === 8 ? 8 : from + JOINT.half, z1 = to === 8 ? 8 : to - JOINT.half;
        for (const [x0, x1, u] of [[-2, 0, 14], [0, 16, 0], [16, 18, 0]]) {
            const face = (...uv) => ({ uv: uv.map(round), texture: "#sleeper" }), v0 = z0 + along, v1 = z1 + along;
            const faces = { up: face(u, v0, u + x1 - x0, v1), down: face(u, v0, u + x1 - x0, v1) };
            if (z0 !== 8) faces.north = face(u, 0, u + x1 - x0, 1);
            if (z1 !== 8) faces.south = face(u, 0, u + x1 - x0, 1);
            if (x0 < 0) faces.west = face(v0, 0, v1, 1);
            if (x1 > 16) faces.east = face(v0, 0, v1, 1);
            box(x0, 0, z0, x1, SLAB_TOP, z1, faces);
        }
        for (const [z, show] of [[from, from !== 8], [to - JOINT.half, to !== 8]]) {
            const end = iron("joint", JOINT.half, JOINT.height);
            if (show) box(-2, 0, z, 18, JOINT.height, z + JOINT.half, { up: iron("joint", 8, JOINT.half), east: end, west: end });
        }
    }

    for (const z of diagonal ? LAMPS_DIAGONAL : LAMPS_STRAIGHT) {
        for (const mirrored of [false, true]) {
            const across = ([x0, x1]) => mirrored ? [16 - x1, 16 - x0] : [x0, x1];
            ironBox("chair", ...across([CHAIR.from, CHAIR.to]), 0, CHAIR.height, z, CHAIR.half);
            for (const clip of CLIPS) ironBox("clip", ...across(clip), CHAIR.height, CLIP.height, z, CLIP.half);
            for (const bolt of BOLTS) ironBox("bolt", ...across(bolt), CLIP.height, BOLT.height, z, BOLT.half);
            for (const shoulder of SHOULDERS) {
                const [x0, x1] = across(shoulder), { height, half } = SHOULDER;
                const side = { uv: [4, 2, 4 + 2 * half, 3], texture: "#sleeper" }, end = { uv: [4, 2, round(4 + x1 - x0), 3], texture: "#sleeper" };
                box(x0, 0.5, z - half, x1, height, z + half, { north: end, east: side, south: end, west: side, up: { uv: [4, 4, round(4 + x1 - x0), 4 + 2 * half], texture: "#sleeper" } });
            }
        }
    }
    return { textures: { ...track.textures, particle: "#sleeper", sleeper: SLAB.texture, iron: "ashenrail:block/slab_track_iron" }, elements };
}

// ---- the third rail --------------------------------------------------------------------------

// where a patch of the third rail's texture is, in a model's units: `length` pixels of it
// along the track, starting from its first
function uv(patch, length, along) {
    const unit = 16 / SIZE;
    const w = along === "x" ? length : patch.w, h = along === "y" ? length : patch.h;
    return [patch.x * unit, patch.y * unit, (patch.x + w) * unit, (patch.y + h) * unit].map(round);
}

// A bar along the track from z0 to z1. `ends`: which of its two end faces show ("north" at
// z0, "south" at z1).
function bar(shape, base, top, sidePatch, topPatch, endPatch, z0, z1, ends, turned) {
    const length = z1 - z0;
    const faces = {
        east: { uv: uv(sidePatch, length, "x"), texture: "#rail" },
        west: { uv: uv(sidePatch, length, "x"), texture: "#rail" },
        up: { uv: uv(topPatch, length, "y"), texture: "#rail" },
    };
    for (const end of ends) faces[end] = { uv: uv(endPatch, 0, null), texture: "#rail" };

    const element = { from: [shape.from, base, round(z0)], to: [shape.to, top, round(z1)] };
    if (turned) element.rotation = { angle: 45, axis: "y", origin: [8, 0, 8] };
    element.faces = faces;
    return element;
}

function lampAt(z, lit, turned) {
    const x0 = 8 - LAMP.width / 2, x1 = 8 + LAMP.width / 2;
    const side = { uv: [0, 4, LAMP.length, 5], texture: "#lamp" };
    const end = { uv: [0, 4, LAMP.width, 5], texture: "#lamp" };

    const element = { from: [x0, BAR.height, round(z - LAMP.length / 2)], to: [x1, BAR.height + LAMP.height, round(z + LAMP.length / 2)] };
    if (turned) element.rotation = { angle: 45, axis: "y", origin: [8, 0, 8] };
    if (lit) {
        // a lit lamp is as bright in the dark as in daylight, and the same on every side
        element.shade = false;
        element.forge_data = { block_light: 15, sky_light: 15, ambient_occlusion: false };
    }
    element.faces = { north: end, east: side, south: end, west: side, up: { uv: [0, 0, LAMP.width, LAMP.length], texture: "#lamp" } };
    return element;
}

function thirdRailElements(diagonal, lit) {
    const elements = [];

    // Straight track is one length to a block. Diagonal track is turned 45 degrees about the
    // middle of the block and is longer than a model may be in one piece, so it is two halves.
    const lengths = diagonal ? [[-OVERHANG, 8, ["north"]], [8, 16 + OVERHANG, ["south"]]] : [[0, 16, ["north", "south"]]];
    for (const [z0, z1, ends] of lengths) {
        elements.push(bar(FOOT, 0, FOOT.height, PATCH.footSide, PATCH.footTop, PATCH.footEnd, z0, z1, ends, diagonal));
        elements.push(bar(BAR, FOOT.height, BAR.height, PATCH.barSide, PATCH.barTop, PATCH.barEnd, z0, z1, ends, diagonal));
    }
    for (const z of diagonal ? LAMPS_DIAGONAL : LAMPS_STRAIGHT) elements.push(lampAt(z, lit, diagonal));
    return elements;
}

function poweredTrack(track, diagonal, lit) {
    return {
        textures: {
            ...track.textures,
            rail: "ashenrail:block/third_rail",
            lamp: lit ? "ashenrail:block/third_rail_lamp_lit" : "ashenrail:block/third_rail_lamp",
        },
        elements: [...track.elements, ...thirdRailElements(diagonal, lit)],
    };
}

// ---- writing ---------------------------------------------------------------------------------

let written = 0;
function save(folder, name, text) {
    const file = path.join(folder, name);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, text);
    written++;
}

const json = value => JSON.stringify(value, null, 2) + "\n";

// a whole model as text: one line to a face, the way Blockbench writes them
function modelText(model, drawing) {
    const flat = value => JSON.stringify(value).replace(/"([a-z_0-9#]+)":/gi, '"$1": ').replace(/,/g, ", ");
    let out = "{\n";
    out += '\t"credit": ' + JSON.stringify("Made by model_tools/TrackModelBuilder.js from " + drawing + " - change that drawing or the tool and run it again, not this file") + ",\n";
    out += '\t"textures": {\n' + Object.entries(model.textures).map(([key, value]) => '\t\t"' + key + '": "' + value + '"').join(",\n") + "\n\t},\n";
    out += '\t"elements": [\n';
    out += model.elements.map(element => {
        const lines = ['\t\t\t"from": ' + flat(element.from), '\t\t\t"to": ' + flat(element.to)];
        for (const key of ["rotation", "shade", "forge_data"]) if (key in element) lines.push('\t\t\t"' + key + '": ' + flat(element[key]));
        lines.push('\t\t\t"faces": {\n' + Object.entries(element.faces).map(([side, face]) => '\t\t\t\t"' + side + '": ' + flat(face)).join(",\n") + "\n\t\t\t}");
        return "\t\t{\n" + lines.join(",\n") + "\n\t\t}";
    }).join(",\n");
    out += "\n\t]\n}\n";
    JSON.parse(out);
    return out;
}

// the game's list of materials, to check this one against
function materialsInTheGame() {
    const code = fs.readFileSync(MATERIALS_JAVA, "utf8").replace(/\/\/.*$/gm, "");
    const body = code.slice(code.indexOf("{") + 1);
    return body.slice(0, body.indexOf(";")).split(",").map(name => name.trim().toLowerCase()).filter(name => name);
}

const inTheGame = materialsInTheGame().join(", "), here = MATERIALS.map(material => material.id).join(", ");
if (inTheGame !== here) {
    throw new Error("the materials here are not the ones in TrackMaterial.java\n  here:        " + here + "\n  in the game: " + inTheGame);
}

// the models that are the whole thing: the track with sleepers, and slab track
const wholeModels = (straight, diagonal) => ({
    plain: {
        "": [straight, "narrow_track.json"],
        "_diagonal": [atHeight(diagonal, HEIGHT.diagonal), "narrow_track_diagonal.json"],
        "_crossing": [atHeight(straight, HEIGHT.straightAcross, true), "narrow_track.json"],
        "_diagonal_crossing": [atHeight(diagonal, HEIGHT.diagonalAcross), "narrow_track_diagonal.json"],
    },
    powered: {
        "": [poweredTrack(straight, false, false), "narrow_track.json"],
        "_on": [poweredTrack(straight, false, true), "narrow_track.json"],
        "_diagonal": [atHeight(poweredTrack(diagonal, true, false), HEIGHT.diagonal), "narrow_track_diagonal.json"],
        "_diagonal_on": [atHeight(poweredTrack(diagonal, true, true), HEIGHT.diagonal), "narrow_track_diagonal.json"],
    },
});
const WHOLE = new Map([
    [OAK, wholeModels(trackElements("narrow_track.json"), trackElements("narrow_track_diagonal.json"))],
    [SLAB, wholeModels(slabTrack("narrow_track.json", false), slabTrack("narrow_track_diagonal.json", true))],
]);

// the ways a track can run in its block: which drawing it is, and how far that is turned
const WAYS = { z: ["", 0], x: ["", 90], nw_se: ["_diagonal", 0], ne_sw: ["_diagonal", 90] };

// ---- the switch lever ------------------------------------------------------------------------
//
// A block of track that a junction begins at has a small switch lever beside it (TrackLever in
// the game's code): a base on the ground, the box the lever turns in, the lever itself with a
// red grip, and a rod from the base to the nearer rail. It is one drawing, track_lever.json,
// made for track that runs north to south, on the east of it; and the same again,
// track_lever_diagonal.json, moved to the north-east corner for track that runs from the
// north-west to the south-east. Both stand past the ends of the sleepers. The blockstates turn
// them to the side of the track the game asks for.

// where the middle of the base is: beside straight track, and beside diagonal track
const LEVER_AT = { "": [20.0, 8.0], "_diagonal": [17.0, -1.0] };

// how far each drawing is turned for each way track runs, and each side of it. (Left and
// right are those of the way the track runs, from end A to end B - see TrackShape in the
// game's code: the left of track that runs north to south is the east.)
const LEVER_TURNS = { z: { left: 0, right: 180 }, x: { left: 270, right: 90 }, nw_se: { left: 0, right: 180 }, ne_sw: { left: 90, right: 270 } };

// the texture, 16 x 16: where each of its patches is, in pixels
const LEVER_PATCH = {
    baseTop: { x: 0, y: 0, w: 3, h: 4 },
    baseSide: { x: 0, y: 5, w: 4, h: 1 },
    boxTop: { x: 5, y: 0, w: 2, h: 2 },
    boxSide: { x: 5, y: 3, w: 2, h: 2 },
    arm: { x: 8, y: 0, w: 1, h: 6 },
    grip: { x: 10, y: 0, w: 2, h: 2 },
    rod: { x: 0, y: 8, w: 3, h: 1 },
};
const LEVER_IRON = [0x4A4A50, 0x45454B, 0x505056];
const LEVER_IRON_EDGE = [0x5E5E65, 0x595960];
const LEVER_IRON_SIDE = [0x38383D, 0x343439];
const LEVER_BOX = [0x6A6A72, 0x64646C];
const LEVER_BOX_SIDE = [0x54545B, 0x4F4F56];
const LEVER_ARM = [0x9A9AA2, 0x8E8E96];
const LEVER_GRIP = [0xB3312C, 0xA02722];
const LEVER_ROD = [0x7C7C84, 0x74747C];

function leverTexture() {
    return image(16, (x, y) => {
        const p = LEVER_PATCH;
        if (inside(p.baseTop, x, y)) {
            const edge = x === p.baseTop.x || x === p.baseTop.x + p.baseTop.w - 1 || y === p.baseTop.y || y === p.baseTop.y + p.baseTop.h - 1;
            return pick(edge ? LEVER_IRON_EDGE : LEVER_IRON, x, y, 11);
        }
        if (inside(p.baseSide, x, y)) return pick(LEVER_IRON_SIDE, x, y, 12);
        if (inside(p.boxTop, x, y)) return pick(LEVER_BOX, x, y, 13);
        if (inside(p.boxSide, x, y)) return pick(LEVER_BOX_SIDE, x, y, 14);
        if (inside(p.arm, x, y)) return pick(LEVER_ARM, x, y, 15);
        if (inside(p.grip, x, y)) return pick(LEVER_GRIP, x, y, 16);
        if (inside(p.rod, x, y)) return pick(LEVER_ROD, x, y, 17);
        // (nothing is drawn from the rest: it is iron too, for the small copies of the texture)
        return LEVER_IRON[0];
    });
}

// one box of the lever: its top and bottom from one patch, its four sides from another, each
// showing as much of its patch as it is big
function leverBox(from, to, top, side, rotation) {
    const [dx, dy, dz] = [to[0] - from[0], to[1] - from[1], to[2] - from[2]];
    const part = (patch, w, h) => ({ uv: [patch.x, patch.y, round(patch.x + Math.min(w, patch.w)), round(patch.y + Math.min(h, patch.h))], texture: "#lever" });
    const element = {
        from: from.map(round), to: to.map(round),
        faces: {
            north: part(side, dx, dy), south: part(side, dx, dy),
            east: part(side, dz, dy), west: part(side, dz, dy),
            up: part(top, dx, dz), down: part(top, dx, dz),
        },
    };
    if (rotation) element.rotation = rotation;
    return element;
}

function leverModel(which) {
    const [x, z] = LEVER_AT[which];
    const p = LEVER_PATCH;
    // the lever leans along the track, like the game's own levers
    const lean = { origin: [x, 2.25, z], axis: "x", angle: 45 };

    const elements = [
        leverBox([x - 1.5, 0.0, z - 2.0], [x + 1.5, 1.0, z + 2.0], p.baseTop, p.baseSide),
        leverBox([x - 1.0, 1.0, z - 1.0], [x + 1.0, 2.5, z + 1.0], p.boxTop, p.boxSide),
        leverBox([x - 0.5, 2.0, z - 0.5], [x + 0.5, 7.0, z + 0.5], p.arm, p.arm, lean),
        leverBox([x - 0.75, 6.5, z - 0.75], [x + 0.75, 8.5, z + 0.75], p.grip, p.grip, lean),
    ];

    // The rod to the rail: it lies under the height of the sleepers, between two of them, from
    // the foot of the nearer rail (8 from the middle of the track) into the base.
    if (which === "") {
        elements.push(leverBox([16.0, 0.25, z - 0.5], [x - 1.0, 0.75, z + 0.5], p.rod, p.rod));
    } else {
        // (beside diagonal track it runs corner-ward: a box turned an eighth, about its middle)
        const reach = [7.9, 11.6], middle = (reach[0] + reach[1]) / 2.0 / Math.SQRT2, half = (reach[1] - reach[0]) / 2.0;
        const [cx, cz] = [8.0 + middle, 8.0 - middle];
        elements.push(leverBox([cx - half, 0.25, cz - 0.5], [cx + half, 0.75, cz + 0.5], p.rod, p.rod,
            { origin: [round(cx), 0.5, round(cz)], axis: "y", angle: 45 }));
    }

    return { textures: { lever: "ashenrail:block/track_lever", particle: "ashenrail:block/track_lever" }, elements };
}

// ---- the ballast -----------------------------------------------------------------------------
//
// Broken stone under the track. Its shape is made by the game's code (TrackBallastModel.java): the
// models here only say which way the track over it runs. The blocks of ballast have the same textures, 16 x 16
// and seamless: a to d are the four shades of the first rock, from its lit side to its shadow, e to h those of
// the second, and so on; a dot is a gap between the stones.
//
// There are two kinds: what each is called in the blockstates (see BallastKind in the game's code) and in
// the files, and its colors. Those of the dark one are the deepslate's.
const BALLASTS = [
    {
        state: "true", texture: "track_ballast", gap: 0x3A3C3F, rock: [
            [0xB0B2B3, 0x9B9EA0, 0x85888A, 0x6A6C6F],
            [0x9DA1A5, 0x888C91, 0x73777C, 0x5A5E63],
            [0xA29D96, 0x8D8882, 0x78736D, 0x5D5A55],
            [0x85888B, 0x717477, 0x5F6265, 0x4B4E51],
        ],
    },
    {
        state: "deepslate", texture: "track_ballast_deepslate", gap: 0x1F1F26, rock: [
            [0x7A7A7C, 0x646466, 0x515153, 0x3D3D43],
            [0x6A6A72, 0x55555C, 0x46464D, 0x34343B],
            [0x6E6C6B, 0x5A5958, 0x4A4A4B, 0x38383B],
            [0x58585E, 0x4A4A4F, 0x3D3D43, 0x2F2F37],
        ],
    },
];
const BALLAST = [
    "ghbcdmneffabcee.",
    "aaeefno.ghbcdffg",
    "abefg.pab.aa.gh.",
    "bc.gh.abbcbbcehb",
    ".mnab.mcd.cdeef.",
    "mnobcmnoefiiffg.",
    "nopcdno.ffijkhhe",
    "f.pmmmn.ghjkleee",
    "ghmmnnno.aabefff",
    ".mnno.pijbbcfgha",
    "cdnommijj.de..ab",
    "d.emnnokl.ef.nnc",
    ".efnoppmnffgnop.",
    "efghppmnnmn.mmne",
    "e.habbnopnopmnne",
    "fgabbcmpe.panope",
];

function ballastTexture({ rock, gap }) {
    return image(16, (x, y) => {
        const c = BALLAST[y].charCodeAt(x) - 97;
        return c < 0 ? gap : rock[c >> 2][c & 3];
    });
}

// Which models a block of track is drawn with, for the track it was laid as ("axis") and the
// track laid across that, if one was ("cross").
function blockstate(material, powered) {
    const plain = which => "ashenrail:block/" + modelName(material, false, which);
    const own = which => "ashenrail:block/" + modelName(material, powered, which);
    const turned = (model, y) => y ? { model, y } : { model };
    const others = (way, alike) => Object.keys(WAYS).filter(other => other !== way && (WAYS[other][0] === WAYS[way][0]) === alike).join("|");

    const parts = [];

    // The track it was laid as. Diagonal track the other way, and straight track east to
    // west, are the same models turned a quarter.
    for (const [axis, [which, y]] of Object.entries(WAYS)) {
        if (!powered) {
            parts.push({ when: { axis }, apply: turned(plain(which), y) });
            continue;
        }
        // Powered track has its third rail, with its lamps dark or lit - but not where another
        // track crosses it: the third rail has a gap there, for the other track's rails, and
        // the block is drawn as plain track.
        for (const on of [false, true]) {
            parts.push({ when: { axis, cross: "none", powered: String(on) }, apply: turned(own(which + (on ? "_on" : "")), y) });
        }
        parts.push({ when: { axis, cross: Object.keys(WAYS).filter(other => other !== axis).join("|") }, apply: turned(plain(which), y) });
    }

    // The track laid across it: over a track of its own kind (straight over straight, diagonal
    // over diagonal) it is the drawing made for that; over the other kind it is the ordinary
    // one, which is at another height than that already.
    for (const [cross, [which, y]] of Object.entries(WAYS)) {
        parts.push({ when: { cross, axis: others(cross, true) }, apply: turned(plain(which + "_crossing"), y) });
        parts.push({ when: { cross, axis: others(cross, false) }, apply: turned(plain(which), y) });
    }

    // The switch lever, where the block has one: on the side of the track it stands on.
    for (const [axis, turns] of Object.entries(LEVER_TURNS)) {
        for (const [lever, y] of Object.entries(turns)) {
            parts.push({ when: { axis, lever }, apply: turned("ashenrail:block/track_lever" + WAYS[axis][0], y) });
        }
    }

    // The ballast, where it has some: under each track in it.
    for (const way of Object.keys(WAYS)) {
        for (const track of ["axis", "cross"]) {
            for (const { state, texture } of BALLASTS) parts.push({ when: { [track]: way, ballast: state }, apply: { model: "ashenrail:block/" + texture + "_" + way } });
        }
    }
    return { multipart: parts };
}

for (const powered of [false, true]) {
    const model = (material, which) => "ashenrail:block/" + modelName(material, powered, which);

    for (const material of MATERIALS) {
        const id = trackId(material, powered), base = drawnAs(material);

        // the models: the whole thing, or that of another material with this one's texture
        for (const [which, [whole, drawing]] of Object.entries(WHOLE.get(base)[powered ? "powered" : "plain"])) {
            save(MODELS, modelName(material, powered, which) + ".json", material === base ? modelText(whole, drawing)
                : json({ parent: model(base, which), textures: { sleeper: material.texture } }));
        }

        save(BLOCKSTATES, id + ".json", json(blockstate(material, powered)));

        // The item: the oak one has how it is held and shown, and is the straight oak model
        // (only its line saying which model that is, is written here), and so is the first slab
        // track; the others are those with another texture.
        if (material === base) {
            const item = fs.readFileSync(path.join(ITEM_MODELS, trackId(OAK, powered) + ".json"), "utf8");
            save(ITEM_MODELS, id + ".json", item.replace(/"parent"\s*:\s*"[^"]*"/, "\"parent\": \"" + model(base, "") + "\""));
        } else {
            save(ITEM_MODELS, id + ".json", json({ parent: "ashenrail:item/" + trackId(base, powered), textures: { sleeper: material.texture } }));
        }

        save(LOOT, id + ".json", json({
            type: "minecraft:block",
            pools: [{
                rolls: 1,
                entries: [{ type: "minecraft:item", name: "ashenrail:" + id }],
                conditions: [{ condition: "minecraft:survives_explosion" }],
            }],
        }));
    }
}

// The names. The tracks' lines of the language file are written again, together, where the
// first of them was; every other line is left as it is.
const names = {};
for (const powered of [false, true]) {
    for (const material of MATERIALS) names["block.ashenrail." + trackId(material, powered)] = trackName(material, powered);
}
const language = JSON.parse(fs.readFileSync(LANG, "utf8")), renamed = {};
for (const [key, text] of Object.entries(language)) {
    if (!(key in names)) renamed[key] = text;
    else if (!(Object.keys(names)[0] in renamed)) Object.assign(renamed, names);
}
Object.assign(renamed, names);
fs.writeFileSync(LANG, json(renamed));

for (const which of Object.keys(LEVER_AT)) save(MODELS, "track_lever" + which + ".json", json(leverModel(which)));
save(TEXTURES, "track_lever.png", png(16, leverTexture()));
for (const ballast of BALLASTS) {
    const texture = "ashenrail:block/" + ballast.texture;
    for (const way of Object.keys(WAYS)) {
        save(MODELS, ballast.texture + "_" + way + ".json", json({ loader: "ashenrail:track_ballast", axis: way, textures: { ballast: texture, particle: texture } }));
    }
    save(TEXTURES, ballast.texture + ".png", png(16, ballastTexture(ballast)));
}
save(TEXTURES, "slab_track_iron.png", png(16, slabIron()));
save(TEXTURES, "third_rail.png", png(SIZE, thirdRail()));
save(TEXTURES, "third_rail_lamp.png", png(16, lamp(LAMP_OFF)));
save(TEXTURES, "third_rail_lamp_lit.png", png(16, lamp(LAMP_ON)));

console.log("wrote " + written + " files for " + MATERIALS.length + " materials, and the tracks' names in lang/en_us.json");
