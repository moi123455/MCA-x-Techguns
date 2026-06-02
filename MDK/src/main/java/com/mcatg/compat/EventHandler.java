package com.mcatg.compat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Random;

public class EventHandler {
    
    private static final Random RANDOM = new Random();
    private static boolean techgunsPresent = Loader.isModLoaded("techguns");
    
    @SubscribeEvent
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (!techgunsPresent) return;
        if (event.getWorld().isRemote) return;
        
        Entity entity = event.getEntity();
        if (entity == null) return;
        
        String className = entity.getClass().getName();
        if (!className.equals("mca.entity.EntityVillagerMCA")) return;
        
        // Evitar modificar dos veces
        try {
            Field modifiedField = entity.getClass().getDeclaredField("techgunsCompatModified");
            modifiedField.setAccessible(true);
            if (modifiedField.getBoolean(entity)) return;
            modifiedField.setBoolean(entity, true);
        } catch (NoSuchFieldException e) {
            try {
                entity.getClass().getDeclaredField("techgunsCompatModified");
            } catch (NoSuchFieldException e2) {
                try {
                    Field field = entity.getClass().getSuperclass().getDeclaredField("techgunsCompatModified");
                    field.setAccessible(true);
                    if (field.getBoolean(entity)) return;
                    field.setBoolean(entity, true);
                } catch (Exception ex) {
                    // Campo no existe, continuar
                }
            }
        } catch (Exception e) {
            // Ignorar
        }
        
        MCACompatMod.logger.info("MCA Techguns Compat: Modifying villager " + entity.getName());
        
        // 1. Eliminar IA de huir
        removeFleeAI(entity);
        
        // 2. Añadir IA de ataque cuerpo a cuerpo
        addMeleeAttackAI(entity);
        
        // 3. Añadir objetivo: todos los mobs hostiles
        addHostileTarget(entity);
        
        // 4. Equipar arma aleatoria (50% probabilidad)
        equipRandomWeapon(entity);
    }
    
    @SubscribeEvent
    public void onSetAttackTarget(LivingSetAttackTargetEvent event) {
        if (!techgunsPresent) return;
        
        EntityLivingBase entity = event.getEntityLiving();
        if (entity == null) return;
        
        String className = entity.getClass().getName();
        if (!className.equals("mca.entity.EntityVillagerMCA")) return;
        
        EntityLivingBase target = event.getTarget();
        if (target == null) return;
        
        // Si el objetivo es un mob hostil, asegurar que el aldeano ataque
        if (target instanceof IMob) {
            entity.setAttackTarget(target);
            MCACompatMod.logger.debug("MCA Techguns Compat: Villager targeting " + target.getName());
        }
    }
    
    private void removeFleeAI(Object villager) {
        try {
            // Acceder a las tareas del aldeano
            Field tasksField = villager.getClass().getDeclaredField("field_70714_bg");
            tasksField.setAccessible(true);
            Object tasks = tasksField.get(villager);
            
            Field taskEntriesField = tasks.getClass().getDeclaredField("field_75782_a");
            taskEntriesField.setAccessible(true);
            java.util.List<?> taskEntries = (java.util.List<?>) taskEntriesField.get(tasks);
            
            ArrayList<Object> toRemove = new ArrayList<>();
            for (Object entry : taskEntries) {
                Field actionField = entry.getClass().getDeclaredField("field_75733_a");
                actionField.setAccessible(true);
                Object action = actionField.get(entry);
                if (action.getClass().getName().contains("AvoidEntity")) {
                    toRemove.add(entry);
                }
            }
            
            for (Object entry : toRemove) {
                taskEntries.remove(entry);
            }
            
            MCACompatMod.logger.info("MCA Techguns Compat: Removed flee AI");
        } catch (Exception e) {
            MCACompatMod.logger.warn("MCA Techguns Compat: Could not remove flee AI", e);
        }
    }
    
    private void addMeleeAttackAI(Object villager) {
        try {
            Field tasksField = villager.getClass().getDeclaredField("field_70714_bg");
            tasksField.setAccessible(true);
            Object tasks = tasksField.get(villager);
            
            Method addTaskMethod = tasks.getClass().getMethod("func_75776_a", int.class, net.minecraft.entity.ai.EntityAIBase.class);
            
            EntityAIAttackMelee attackMelee = new EntityAIAttackMelee((net.minecraft.entity.EntityCreature) villager, 1.0, true);
            addTaskMethod.invoke(tasks, 1, attackMelee);
            
            MCACompatMod.logger.info("MCA Techguns Compat: Added melee attack AI");
        } catch (Exception e) {
            MCACompatMod.logger.warn("MCA Techguns Compat: Could not add melee attack AI", e);
        }
    }
    
    private void addHostileTarget(Object villager) {
        try {
            Field targetTasksField = villager.getClass().getDeclaredField("field_70715_bh");
            targetTasksField.setAccessible(true);
            Object targetTasks = targetTasksField.get(villager);
            
            Method addTaskMethod = targetTasks.getClass().getMethod("func_75776_a", int.class, net.minecraft.entity.ai.EntityAIBase.class);
            
            EntityAINearestAttackableTarget<?> hostileTarget = new EntityAINearestAttackableTarget<>((net.minecraft.entity.EntityCreature) villager, IMob.class, true);
            addTaskMethod.invoke(targetTasks, 0, hostileTarget);
            
            MCACompatMod.logger.info("MCA Techguns Compat: Added hostile mob target");
        } catch (Exception e) {
            MCACompatMod.logger.warn("MCA Techguns Compat: Could not add hostile target", e);
        }
    }
    
    private void equipRandomWeapon(Object villager) {
        // 50% de probabilidad
        if (RANDOM.nextFloat() >= 0.5f) return;
        
        try {
            Class<?> techgunsClass = Class.forName("techguns.TGuns");
            Field gunsField = techgunsClass.getField("guns");
            ArrayList<?> guns = (ArrayList<?>) gunsField.get(null);
            
            if (guns == null || guns.isEmpty()) return;
            
            // Lista de armas permitidas
            String[] allowedWeapons = {"m4", "ak47", "thompson", "pistol", "revolver", "combatshotgun", "pdw"};
            ArrayList<Object> validGuns = new ArrayList<>();
            
            for (Object gun : guns) {
                String gunName = gun.getClass().getSimpleName().toLowerCase();
                for (String allowed : allowedWeapons) {
                    if (gunName.contains(allowed)) {
                        validGuns.add(gun);
                        break;
                    }
                }
            }
            
            if (validGuns.isEmpty()) return;
            
            Object randomGun = validGuns.get(RANDOM.nextInt(validGuns.size()));
            ItemStack gunStack = new ItemStack((net.minecraft.item.Item) randomGun);
            
            // Recargar el arma completamente
            Method reloadMethod = randomGun.getClass().getMethod("reloadAmmo", ItemStack.class, int.class);
            Field clipsizeField = randomGun.getClass().getField("clipsize");
            int clipsize = clipsizeField.getInt(randomGun);
            reloadMethod.invoke(randomGun, gunStack, clipsize);
            
            // Equipar en la mano principal
            Method setItemMethod = villager.getClass().getMethod("func_184201_a", net.minecraft.inventory.EntityEquipmentSlot.class, ItemStack.class);
            Class<?> slotClass = Class.forName("net.minecraft.inventory.EntityEquipmentSlot");
            Field mainhandField = slotClass.getField("MAINHAND");
            setItemMethod.invoke(villager, mainhandField.get(null), gunStack);
            
            MCACompatMod.logger.info("MCA Techguns Compat: Equipped villager with " + randomGun.getClass().getSimpleName());
        } catch (Exception e) {
            MCACompatMod.logger.warn("MCA Techguns Compat: Could not equip weapon", e);
        }
    }
}