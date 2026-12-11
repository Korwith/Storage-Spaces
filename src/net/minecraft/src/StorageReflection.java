package net.minecraft.src;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * Reflection for Storage Spaces that works on every Minecraft version, like Kirmod's KirUtil.findField: give the
 * vanilla member's MCP name only, as a string literal. ci/layout.py checks every name against the version's
 * mappings (the build fails on a name the version doesn't have) and writes its obfuscated names into
 * StorageReflectionNames, Storage Spaces' own table: Kirmod's KirNames only lists the names Kirmod itself uses.
 */
public final class StorageReflection
{
    private static Map classTable;
    private static Map fieldTable;
    private static Map methodTable;

    private StorageReflection()
    {
    }

    /** A declared field by its MCP name (in MCP and in a release), made accessible, or null (logged). */
    public static Field findField(Class owner, String name)
    {
        return KirUtil.findField(owner, names(fieldTable(), owner, name));
    }

    /** A declared method by its MCP name and parameter types (none by default), or null (logged). */
    public static Method findMethod(Class owner, String name, Class ... params)
    {
        String[] candidates = names(methodTable(), owner, name);

        for (int i = 0; i < candidates.length; i++)
        {
            try
            {
                Method m = owner.getDeclaredMethod(candidates[i], params);
                m.setAccessible(true);
                return m;
            }
            catch (NoSuchMethodException e)
            {
                // Try the next name.
            }
        }

        KirUtil.log("Method " + owner.getName() + "." + name + " not found", (Throwable)null);
        return null;
    }

    /** A field's value, or null when the field is missing or can't be read. */
    public static Object get(Field field, Object owner)
    {
        try
        {
            return field != null ? field.get(owner) : null;
        }
        catch (Exception e)
        {
            return null;
        }
    }

    /**
     * Copies the instance fields that base and its superclasses declare from one object to another (both base or a
     * subclass of it): a stand-in takes over the state of the vanilla object it replaces. Unlike KirUtil.copyFields,
     * fields of from's own subclass (another mod's) are left out, since to may not have them.
     */
    public static void copyFields(Class base, Object from, Object to) throws IllegalAccessException
    {
        for (Class c = base; c != null && c != Object.class; c = c.getSuperclass())
        {
            Field[] fields = c.getDeclaredFields();

            for (int i = 0; i < fields.length; i++)
            {
                if (!java.lang.reflect.Modifier.isStatic(fields[i].getModifiers()))
                {
                    fields[i].setAccessible(true);
                    fields[i].set(to, fields[i].get(from));
                }
            }
        }
    }

    /** The names a member may have at runtime: the MCP name, then what StorageReflectionNames lists for it. */
    private static String[] names(Map table, Class owner, String name)
    {
        String cls = mcpClassName(owner);
        String found = cls != null ? (String)table.get(cls + "." + name) : null;

        if (found == null)
        {
            return new String[] {name};
        }

        String[] others = found.split(" ");
        String[] all = new String[others.length + 1];
        all[0] = name;
        System.arraycopy(others, 0, all, 1, others.length);
        return all;
    }

    private static String mcpClassName(Class owner)
    {
        String name = owner.getName();

        if (name.startsWith("net.minecraft."))
        {
            return name.substring(name.lastIndexOf('.') + 1);
        }

        if (classTable == null)
        {
            classTable = table(StorageReflectionNames.CLASSES);
        }

        return (String)classTable.get(name);
    }

    private static Map fieldTable()
    {
        if (fieldTable == null)
        {
            fieldTable = table(StorageReflectionNames.FIELDS);
        }

        return fieldTable;
    }

    private static Map methodTable()
    {
        if (methodTable == null)
        {
            methodTable = table(StorageReflectionNames.METHODS);
        }

        return methodTable;
    }

    private static Map table(String[] pairs)
    {
        Map map = new HashMap();

        for (int i = 0; i + 1 < pairs.length; i += 2)
        {
            map.put(pairs[i], pairs[i + 1]);
        }

        return map;
    }
}
