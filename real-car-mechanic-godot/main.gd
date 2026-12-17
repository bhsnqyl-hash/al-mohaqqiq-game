extends Node3D

const WALK_SPEED := 3.2
const LOOK_SENS := 0.004
var camera: Camera3D
var player: Node3D
var hood_pivot: Node3D
var hood_open := false
var inspected := {}
var task_index := 0
var tasks := ["البطارية", "فلتر الهواء", "شمعات الإشعال", "خرطوم الرديتر", "سير المحرك"]
var status_label: Label
var task_label: Label
var touch_move := Vector2.ZERO
var look_finger := -1
var last_touch := Vector2.ZERO
var mobile_buttons := {}

func _ready() -> void:
    _build_world()
    _build_player()
    _build_ui()
    _update_task()

func _build_world() -> void:
    var world_env := WorldEnvironment.new()
    var env := Environment.new()
    env.background_mode = Environment.BG_SKY
    env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
    env.ambient_light_color = Color(0.62, 0.68, 0.76)
    env.ambient_light_energy = 0.65
    env.tonemap_mode = Environment.TONE_MAPPER_FILMIC
    world_env.environment = env
    add_child(world_env)

    var sun := DirectionalLight3D.new()
    sun.rotation_degrees = Vector3(-48, -32, 0)
    sun.light_energy = 1.4
    sun.shadow_enabled = true
    add_child(sun)

    _box(self, "Garage Floor", Vector3(0, -0.18, 0), Vector3(16, 0.35, 18), Color(0.20, 0.23, 0.25))
    _box(self, "Back Wall", Vector3(0, 3.1, -8.8), Vector3(16, 6.2, 0.3), Color(0.27, 0.31, 0.34))
    _box(self, "Left Wall", Vector3(-7.8, 3.1, 0), Vector3(0.3, 6.2, 18), Color(0.24, 0.28, 0.31))
    _box(self, "Right Wall", Vector3(7.8, 3.1, 0), Vector3(0.3, 6.2, 18), Color(0.24, 0.28, 0.31))
    for i in range(5):
        _box(self, "Ceiling Beam", Vector3(-6.5 + i * 3.2, 5.9, 0), Vector3(0.12, 0.12, 17), Color(0.12, 0.15, 0.17))
    _box(self, "Workbench", Vector3(-5.8, 1.0, -4.0), Vector3(2.5, 1.7, 0.9), Color(0.13, 0.16, 0.18))
    _box(self, "Tool Cabinet", Vector3(5.9, 1.5, -5.5), Vector3(1.3, 2.8, 1.1), Color(0.65, 0.12, 0.07))
    _box(self, "Garage Door", Vector3(0, 2.7, 8.65), Vector3(7.2, 5.4, 0.18), Color(0.12, 0.17, 0.20))

    _build_car()

func _build_car() -> void:
    var car := Node3D.new()
    car.name = "Service Car"
    car.position = Vector3(0, 0, 0.1)
    add_child(car)
    _box(car, "Lower Chassis", Vector3(0, 0.78, 0), Vector3(2.05, 0.42, 4.35), Color(0.12, 0.22, 0.30))
    _box(car, "Car Body", Vector3(0, 1.12, 0.05), Vector3(2.18, 0.62, 4.45), Color(0.035, 0.31, 0.62))
    _box(car, "Cabin", Vector3(0, 1.78, -0.28), Vector3(1.78, 0.92, 2.25), Color(0.07, 0.11, 0.14))
    _box(car, "Front Windshield", Vector3(0, 2.03, 0.83), Vector3(1.66, 0.62, 0.06), Color(0.10, 0.22, 0.28))
    _box(car, "Rear Windshield", Vector3(0, 2.03, -1.39), Vector3(1.66, 0.62, 0.06), Color(0.10, 0.22, 0.28))
    _box(car, "Front Bumper", Vector3(0, 0.78, 2.27), Vector3(2.2, 0.28, 0.18), Color(0.07, 0.08, 0.09))
    _box(car, "Rear Bumper", Vector3(0, 0.78, -2.25), Vector3(2.2, 0.28, 0.18), Color(0.07, 0.08, 0.09))
    for x in [-1.12, 1.12]:
        for z in [-1.48, 1.48]:
            var wheel := _cylinder(car, "Tyre", Vector3(x, 0.72, z), 0.43, 0.25, Color(0.025, 0.03, 0.035))
            wheel.rotation_degrees.z = 90
            var rim := _cylinder(car, "Alloy Wheel", Vector3(x * 1.005, 0.72, z), 0.22, 0.265, Color(0.55, 0.58, 0.60))
            rim.rotation_degrees.z = 90
    for x in [-0.72, 0.72]:
        _box(car, "Headlight", Vector3(x, 1.12, 2.29), Vector3(0.48, 0.22, 0.07), Color(0.95, 0.88, 0.62))
        _box(car, "Tail Light", Vector3(x, 1.12, -2.29), Vector3(0.42, 0.22, 0.07), Color(0.72, 0.035, 0.025))

    hood_pivot = Node3D.new()
    hood_pivot.name = "Hood Hinge"
    hood_pivot.position = Vector3(0, 1.48, 1.98)
    car.add_child(hood_pivot)
    _box(hood_pivot, "Opening Hood", Vector3(0, 0, -0.78), Vector3(2.12, 0.12, 1.62), Color(0.035, 0.31, 0.62))
    _build_engine(car)

func _build_engine(parent: Node3D) -> void:
    var engine := Node3D.new()
    engine.name = "Detailed Engine Bay"
    engine.position = Vector3(0, 1.34, 1.25)
    parent.add_child(engine)
    _box(engine, "Engine Block", Vector3(0, 0.08, 0), Vector3(0.92, 0.72, 1.12), Color(0.25, 0.28, 0.30))
    _box(engine, "Valve Cover", Vector3(0, 0.49, -0.05), Vector3(0.78, 0.16, 0.78), Color(0.12, 0.14, 0.16))
    _box(engine, "Air Filter Housing", Vector3(-0.62, 0.34, 0.15), Vector3(0.58, 0.32, 0.62), Color(0.09, 0.10, 0.11))
    _box(engine, "Battery", Vector3(0.72, 0.25, 0.38), Vector3(0.46, 0.42, 0.56), Color(0.12, 0.16, 0.12))
    _box(engine, "Radiator", Vector3(0, 0.12, 0.86), Vector3(1.42, 0.54, 0.16), Color(0.34, 0.38, 0.40))
    _pipe(engine, Vector3(0.44, 0.48, 0.44), Vector3(0.48, 0.32, 0.82), 0.09, Color(0.56, 0.08, 0.04))
    _pipe(engine, Vector3(-0.28, 0.58, -0.18), Vector3(-0.28, 0.54, -0.68), 0.055, Color(0.68, 0.68, 0.70))
    for i in range(4):
        _cylinder(engine, "Ignition Coil", Vector3(-0.28 + i * 0.19, 0.62, -0.18), 0.055, 0.22, Color(0.08, 0.09, 0.10))
    _cylinder(engine, "Alternator Pulley", Vector3(0.52, 0.10, -0.46), 0.20, 0.13, Color(0.48, 0.50, 0.52))

func _build_player() -> void:
    player = Node3D.new()
    player.position = Vector3(0, 0, 5.7)
    add_child(player)
    camera = Camera3D.new()
    camera.position = Vector3(0, 1.65, 0)
    camera.rotation_degrees.x = -8
    camera.current = true
    player.add_child(camera)

func _build_ui() -> void:
    var layer := CanvasLayer.new()
    add_child(layer)
    var panel := PanelContainer.new()
    panel.anchor_left = 0.02
    panel.anchor_right = 0.98
    panel.anchor_top = 0.02
    panel.anchor_bottom = 0.19
    layer.add_child(panel)
    var column := VBoxContainer.new()
    panel.add_child(column)
    var title := Label.new()
    title.text = "REAL CAR MECHANIC 3D  |  ورشة الصيانة"
    title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
    title.add_theme_font_size_override("font_size", 21)
    column.add_child(title)
    task_label = Label.new()
    task_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
    task_label.add_theme_font_size_override("font_size", 18)
    column.add_child(task_label)
    status_label = Label.new()
    status_label.text = "اقترب من مقدمة السيارة وافتح غطاء المحرك"
    status_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
    column.add_child(status_label)

    var bottom := HBoxContainer.new()
    bottom.anchor_left = 0.02
    bottom.anchor_right = 0.98
    bottom.anchor_top = 0.82
    bottom.anchor_bottom = 0.98
    bottom.alignment = BoxContainer.ALIGNMENT_CENTER
    layer.add_child(bottom)
    _add_button(bottom, "◀", "left")
    _add_button(bottom, "▲", "forward")
    _add_button(bottom, "▼", "back")
    _add_button(bottom, "▶", "right")
    _add_button(bottom, "فتح الغطاء", "hood")
    _add_button(bottom, "فحص القطعة", "inspect")

func _add_button(parent: Control, caption: String, action: String) -> void:
    var button := Button.new()
    button.text = caption
    button.custom_minimum_size = Vector2(92, 64)
    button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    button.add_theme_font_size_override("font_size", 16)
    if action in ["left", "right", "forward", "back"]:
        button.button_down.connect(func(): _set_move(action))
        button.button_up.connect(func(): touch_move = Vector2.ZERO)
    else:
        button.pressed.connect(func(): _button_action(action))
    parent.add_child(button)

func _set_move(action: String) -> void:
    match action:
        "left": touch_move = Vector2(-1, 0)
        "right": touch_move = Vector2(1, 0)
        "forward": touch_move = Vector2(0, -1)
        "back": touch_move = Vector2(0, 1)

func _button_action(action: String) -> void:
    match action:
        "left": touch_move.x = -1
        "right": touch_move.x = 1
        "forward": touch_move.y = -1
        "back": touch_move.y = 1
        "hood":
            hood_open = not hood_open
            if is_instance_valid(hood_pivot):
                hood_pivot.rotation.x = deg_to_rad(-68 if hood_open else 0)
            status_label.text = "تم فتح غطاء المحرك" if hood_open else "تم إغلاق غطاء المحرك"
        "inspect":
            if not hood_open:
                status_label.text = "افتح غطاء المحرك أولاً"
            elif player.global_position.distance_to(Vector3(0, 0, 1.8)) > 4.0:
                status_label.text = "اقترب أكثر من مقدمة السيارة"
            else:
                _inspect_part()

func _inspect_part() -> void:
    if task_index >= tasks.size():
        status_label.text = "أنهيت جميع عمليات الفحص التدريبية!"
        return
    inspected[tasks[task_index]] = true
    status_label.text = "تم فحص: " + tasks[task_index]
    task_index += 1
    _update_task()

func _update_task() -> void:
    if task_index >= tasks.size():
        task_label.text = "اكتملت مهام الفحص الخمس"
    else:
        task_label.text = "مهمة الفحص %d/5: %s" % [task_index + 1, tasks[task_index]]

func _process(delta: float) -> void:
    if not is_instance_valid(player):
        return
    var direction := Vector3(touch_move.x, 0, touch_move.y)
    if Input.is_key_pressed(KEY_A): direction.x -= 1
    if Input.is_key_pressed(KEY_D): direction.x += 1
    if Input.is_key_pressed(KEY_W): direction.z -= 1
    if Input.is_key_pressed(KEY_S): direction.z += 1
    if direction.length() > 1:
        direction = direction.normalized()
    var movement := (player.transform.basis * direction)
    movement.y = 0
    player.position += movement * WALK_SPEED * delta
    player.position.x = clampf(player.position.x, -6.7, 6.7)
    player.position.z = clampf(player.position.z, -7.5, 7.5)
    touch_move = Vector2.ZERO

func _input(event: InputEvent) -> void:
    if event is InputEventScreenTouch:
        if event.pressed:
            look_finger = event.index
            last_touch = event.position
        elif event.index == look_finger:
            look_finger = -1
    elif event is InputEventScreenDrag and event.index == look_finger:
        var delta: Vector2 = event.position - last_touch
        player.rotate_y(-delta.x * LOOK_SENS)
        camera.rotate_x(-delta.y * LOOK_SENS)
        camera.rotation.x = clampf(camera.rotation.x, deg_to_rad(-65), deg_to_rad(55))
        last_touch = event.position
    elif event is InputEventMouseMotion and Input.is_mouse_button_pressed(MOUSE_BUTTON_RIGHT):
        player.rotate_y(-event.relative.x * LOOK_SENS)
        camera.rotate_x(-event.relative.y * LOOK_SENS)

func _box(parent: Node, label: String, pos: Vector3, size: Vector3, color: Color) -> MeshInstance3D:
    var mesh := BoxMesh.new()
    mesh.size = size
    var instance := MeshInstance3D.new()
    instance.name = label
    instance.mesh = mesh
    instance.position = pos
    instance.material_override = _material(color, 0.72)
    parent.add_child(instance)
    return instance

func _cylinder(parent: Node, label: String, pos: Vector3, radius: float, height: float, color: Color) -> MeshInstance3D:
    var mesh := CylinderMesh.new()
    mesh.top_radius = radius
    mesh.bottom_radius = radius
    mesh.height = height
    var instance := MeshInstance3D.new()
    instance.name = label
    instance.mesh = mesh
    instance.position = pos
    instance.material_override = _material(color, 0.55)
    parent.add_child(instance)
    return instance

func _pipe(parent: Node, a: Vector3, b: Vector3, radius: float, color: Color) -> void:
    var length := a.distance_to(b)
    var mesh := CylinderMesh.new()
    mesh.top_radius = radius
    mesh.bottom_radius = radius
    mesh.height = length
    var instance := MeshInstance3D.new()
    instance.mesh = mesh
    instance.position = (a + b) * 0.5
    instance.look_at_from_position(instance.position, b, Vector3.UP)
    instance.rotation.x += PI / 2.0
    instance.material_override = _material(color, 0.4)
    parent.add_child(instance)

func _material(color: Color, roughness: float) -> StandardMaterial3D:
    var material := StandardMaterial3D.new()
    material.albedo_color = color
    material.roughness = roughness
    return material
