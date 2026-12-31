config.provides{ slot = "animation_set", slot_label = "Animation set", id = "6.0", label = "6.0" }

function update()
    if not item.isIn("minecraft:shovels") or not item.isIn("minecraft:pickaxes") then return end
    local side = context.isLeft and 1 or -1
    config.pose("swing_shovel", function()
        matrices.rotateY(-80 * side)
        matrices.moveX(0.04 * side)
    end)
end
