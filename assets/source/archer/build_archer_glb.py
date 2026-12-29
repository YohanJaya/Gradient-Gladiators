# Merge the skinned Archer model with Mixamo clips into one GLB (run with the bpy venv python).
import bpy, sys, os, math

SRC = "/home/yohan-jayasinghe/Documents/GIt_Repos/Gradient-Gladiators/assets/source/archer/"
OUT = sys.argv[sys.argv.index("--") + 1]

# game clip name -> source file, and whether to remove forward drift (root motion)
def clip(game_name, file, in_place=False):
    return (game_name, "Archer_%s_Animation.fbx" % file, in_place)

CLIPS = [
    clip("Idle",        "Standing_Idle_01"),
    clip("Walk",        "Standing_Walk_Forward",   True),
    clip("Run",         "Standing_Run_Forward",    True),
    clip("RunBack",     "Standing_Run_Back",       True),
    clip("StrafeLeft",  "Standing_Run_Left",       True),
    clip("StrafeRight", "Standing_Run_Right",      True),
    clip("TurnLeft",    "Standing_Turn_90_Left"),
    clip("TurnRight",   "Standing_Turn_90_Right"),
    clip("Draw",        "Standing_Draw_Arrow"),
    clip("Shoot",       "Standing_Aim_Recoil"),
    clip("Impact",      "Standing_React_Small_From_Front"),
    clip("Death",       "Standing_Death_Backward_01"),
]
LOCK_IN_PLACE = {}

bpy.ops.wm.read_factory_settings(use_empty=True)

def armatures():
    return [o for o in bpy.data.objects if o.type == 'ARMATURE']

bpy.ops.import_scene.fbx(filepath=SRC + "Archer_Model.fbx")
target = armatures()[0]
if target.animation_data:
    target.animation_data.action = None
print("target armature:", target.name, "bones:", len(target.data.bones))

def fcurves_of(action):
    for layer in action.layers:
        for strip in layer.strips:
            for bag in strip.channelbags:
                for fc in bag.fcurves:
                    yield fc

def strip_drift(action):
    # Remove steady travel on the Hips so the clip plays in place (keeps the bobbing).
    hips = [fc for fc in fcurves_of(action)
            if fc.data_path.endswith('pose.bones["mixamorig:Hips"].location')]
    if not hips:
        return
    spans = {fc.array_index: abs(fc.keyframe_points[-1].co[1] - fc.keyframe_points[0].co[1]) for fc in hips}
    axis = max(spans, key=spans.get)
    fc = [f for f in hips if f.array_index == axis][0]
    pts = fc.keyframe_points
    t0, t1 = pts[0].co[0], pts[-1].co[0]
    v0, v1 = pts[0].co[1], pts[-1].co[1]
    for p in pts:
        a = (p.co[0] - t0) / (t1 - t0) if t1 > t0 else 0
        drift = (v1 - v0) * a
        p.co[1] -= drift
        p.handle_left[1] -= drift
        p.handle_right[1] -= drift
    fc.update()
    print("   removed drift on hips axis", axis, "travel", round(v1 - v0, 3))

def lock_horizontal(action):
    # Hold every Hips location axis that travels more than 20 cm at its starting value.
    for fc in fcurves_of(action):
        if not fc.data_path.endswith('pose.bones["mixamorig:Hips"].location'):
            continue
        pts = fc.keyframe_points
        if abs(pts[-1].co[1] - pts[0].co[1]) > 20:
            v0 = pts[0].co[1]
            for p in pts:
                p.co[1] = v0; p.handle_left[1] = v0; p.handle_right[1] = v0
            fc.update()
            print("   locked hips axis", fc.array_index)

if target.animation_data is None:
    target.animation_data_create()

for name, fname, nodrift in CLIPS:
    before = set(o.name for o in bpy.data.objects)
    bpy.ops.import_scene.fbx(filepath=SRC + "animations/" + fname)
    new = [o for o in bpy.data.objects if o.name not in before]
    arm = [o for o in new if o.type == 'ARMATURE'][0]
    action = arm.animation_data.action
    slot = arm.animation_data.action_slot
    action.name = name
    action.use_fake_user = True
    if nodrift:
        strip_drift(action)
    if LOCK_IN_PLACE.get(name):
        lock_horizontal(action)
    track = target.animation_data.nla_tracks.new()
    track.name = name
    start = int(action.frame_range[0])
    st = track.strips.new(name, start, action)
    st.action_slot = action.slots[0]
    st.name = name
    arm.animation_data.action = None
    for o in new:
        bpy.data.objects.remove(o, do_unlink=True)
    print(name, "frames", [round(x) for x in action.frame_range])

target.animation_data.action = None
bpy.ops.export_scene.gltf(
    filepath=OUT, export_format='GLB',
    export_animations=True, export_animation_mode='NLA_TRACKS',
    export_optimize_animation_size=False, export_force_sampling=True,
    export_skins=True, export_yup=True)
print("exported", OUT)
