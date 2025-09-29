package com.example.dungeon.core;

import com.example.dungeon.model.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.*;
import java.util.stream.Collectors;

public class Game {
    private final GameState state = new GameState();
    private final Map<String, Command> commands = new LinkedHashMap<>();
    private int scoreHero = 100;
    private int scoreMonster = 100;

    static {
        WorldInfo.touch("Game");
    }

    public Game() {
        registerCommands();
        bootstrapWorld();
    }

    private void registerCommands() {
        commands.put("help", (ctx, a) -> System.out.println("Команды: " + String.join(", ", commands.keySet())));
        commands.put("gc-stats", (ctx, a) -> {
            Runtime rt = Runtime.getRuntime();
            long free = rt.freeMemory(), total = rt.totalMemory(), used = total - free;
            System.out.println("Память: used=" + used + " free=" + free + " total=" + total);
        });
        commands.put("look", (ctx, a) -> System.out.println(ctx.getCurrent().describe()));
        commands.put("move", (ctx, a) -> {
            String moveIn = String.join(" ", a);
            if(ctx.getCurrent().getNeighbors().get(moveIn) == null){
                throw new InvalidCommandException("Ошибка перемещения игрока. В указанном направлении нет локации");
            }else{
                Optional<Item> hasKey = ctx.getPlayer().getInventory().stream().filter(item -> item.getName().equals("Ключ")).findFirst();
                if(ctx.getCurrent().getNeighbors().get(moveIn).getName().equals("Замок") && hasKey.isPresent()){
                    System.out.println("Замок принадлежит отныне победителю. \nСохранение игры");
                    commands.get("save").execute(ctx,a);
                }else if(ctx.getCurrent().getNeighbors().get(moveIn).getName().equals("Замок") && !hasKey.isPresent()){
                    System.out.println("Дверь закрыта. Найди ключ и впиши свое имя в историю. Перемещение в локацию невозможно");
                }else {
                    System.out.println("Вы перешли в: " + ctx.getCurrent().getNeighbors().get(moveIn).getName());
                    ctx.setCurrent(ctx.getCurrent().getNeighbors().get(moveIn));
                    commands.get("look").execute(ctx, a);
                }
            }
        });
        commands.put("take", (ctx, a) -> {
            if(ctx.getCurrent().getItems().stream().count() == 0) {
                //ошибка возникает, если команда применяется к комнате, в которой нет инвентаря
                throw new InvalidCommandException("Ошибка взятия предмета: нельзя поднять пустоту");
            }else if(a.size() == 0){
                // проверяем, что у команды нет параметра
                throw  new InvalidCommandException("Нужно выбрать предмет");
            }
            else if(a.size() > 0){
                // проверяем, что у команды есть параметр
                String currentItem = String.join(" ", a);
                Optional<Item> isExist = ctx.getCurrent().getItems().stream().filter(item -> item.getName().equals(currentItem)).findFirst();
                if(isExist.isPresent()){
                    System.out.println("Взято: " + isExist.get().getName());
                    ctx.getPlayer().getInventory().add(isExist.get());
                   // System.out.println( ctx.getPlayer().getInventory().get(0).getName());
                }else if(isExist.isEmpty()){
                    throw  new InvalidCommandException("Оглядись внимательнее, воин. Нет такого предмета поблизости");
                }
            }
            else{
                throw  new InvalidCommandException("Здесь нет того, что ты ищещь");
            }
        });
        commands.put("inventory", (ctx, a) -> {
            List<Item> itemList = new ArrayList<>();
            for(int i=0; i < ctx.getPlayer().getInventory().stream().count(); i++ ){
                itemList.add(ctx.getPlayer().getInventory().get(i));
            }
            try {
                if(itemList.size()==0){
                    System.out.println("В инвентаре нет предметов");
                }else{
                    Map<String, List<Item>> inventoryMap = itemList.stream().collect(Collectors.groupingBy(item -> item.getClass().getSimpleName()));
                    inventoryMap.forEach((potion,items)->items.stream().map(Item::getName).sorted().toList());
                    System.out.println("Инвентарь:");
                    inventoryMap.forEach(
                            (potion,items)->
                                    System.out.println(potion +
                                            "(" + items.stream().filter(item -> item.getClass().getSimpleName().equals(potion)).count()+"):" +
                                            items.stream().map(Item::getName).sorted().toList().toString()));
                }
            }catch (Exception e){
                throw new InvalidCommandException("Что-то пошло не так");
            }
        });
        commands.put("use", (ctx, a) -> {
            String useItem = String.join(" ", a);
            if(useItem.isEmpty()){
                throw new InvalidCommandException("Поспешишь - людей насмешишь. Выбери предмет");
            }else{
                Optional<Item> isItemExist = ctx.getCurrent().getItems().stream().filter(item -> item.getName().equals(useItem)).findFirst();
                Optional<Item> inInventory = ctx.getPlayer().getInventory().stream().filter(item -> item.getName().equals(useItem)).findFirst();
                if(isItemExist.isPresent() && inInventory.isPresent()){
                    System.out.println("Использовано: " + isItemExist.get().getName());
                    inInventory.get().apply(ctx);
                }else{
                    throw new InvalidCommandException("Осмотри внимательнее аптечку. Нельзя использовать то, чего нет");
                }

            }
        });
        commands.put("fight", (ctx, a) -> {
            try {
                Monster monster = ctx.getCurrent().getMonster();
                String room = ctx.getCurrent().getName();
                Player hero = ctx.getPlayer();
                if (monster.getName().isBlank() || monster.getName().isEmpty()) {
                    throw new InvalidCommandException("Бой с тенью? Тренировка не помешает, но врага тут нет.");
                } else {
                   // System.out.println("В локации " + room + " прячется " + monster.getName() + ". Характеристики: уровень -" + monster.getLevel() + " здоровье-" + monster.getHp());
                    Random randomFightHero = new Random();
                    Random randomFightMonster = new Random();
                    int fightHero = randomFightHero.nextInt(6);
                    int fightMonster = randomFightMonster.nextInt(6);
                    if(hero.getHp() > 0 && monster.getHp() >0){
                        //если герой наносит удар
                        if (fightHero == 0) {
                            System.out.println("Будь точнее, воин. Монстр не получил урона");
                        } else {
                            hero.setHp(hero.getHp() - fightMonster);
                            System.out.println("Вы бьете " + monster.getName() + " на " + fightHero + ". HP монстра: " + monster.getHp());
                        }

                        //очередь наносить удар у монстра
                        if (fightMonster == 0) {
                            System.out.println("Монстр промахнулся");
                        } else {
                            monster.setHp(monster.getHp() - fightHero);
                            System.out.println(monster.getName() + " отвечает на " + fightMonster + ". Ваш HP: " + monster.getHp());
                        }

                    }else{
                        if (monster.getHp() <= 0) {
                            System.out.println("Враг повержен. Это была эпичная битва");
                            ctx.getCurrent().getItems().add(new Potion("Ключ", 0));
                            System.out.println("Выпал 'Ключ'. Возьми его, замок ждет героя");
                        }
                        if (hero.getHp() <= 0) {
                            System.out.println("Воин пал... Летопись истории будет хранить о нем память");
                            commands.get("exit").execute(ctx,a);
                        }
                    }
                }
            } catch (Exception e) {
                throw new InvalidCommandException("Бой с тенью? Тренировка не помешает, но врага тут нет.");
            }
        });
        commands.put("gc-stats", (ctx, a) ->{
            Runtime runtime = Runtime.getRuntime();
            System.out.println("used / free / total = " + (runtime.totalMemory()-runtime.freeMemory()) +" / " + runtime.freeMemory() + " / "+ runtime.totalMemory());
        });
        commands.put("save", (ctx, a) -> SaveLoad.save(ctx));
        commands.put("load", (ctx, a) -> SaveLoad.load(ctx));
        commands.put("scores", (ctx, a) -> SaveLoad.printScores());
        commands.put("about", (ctx, a) -> System.out.println("Аттестационная работа Славенко Анны. Приятного времяпрепровождения"));
        commands.put("exit", (ctx, a) -> {
            System.out.println("Пока!");
            System.exit(0);
        });
    }

    private void bootstrapWorld() {
        Player hero = new Player("Герой", 20, 5);
        state.setPlayer(hero);

        Room square = new Room("Площадь", "Каменная площадь с фонтаном.");
        Room forest = new Room("Лес", "Шелест листвы и птичий щебет.");
        Room cave = new Room("Пещера", "Темно и сыро.");
        //добавление новой комнаты. Расположение - к северу от Леса
        Room lake = new Room("Озеро", "Тихий плеск волн и безмолвие");
        //добавление локации "Замок". Расположение - к востоку от Озера
        Room castle = new Room("Замок", "Ты почти у цели, воин. Найди ключ и открой дверь");

        square.getNeighbors().put("north", forest);
        forest.getNeighbors().put("north", lake); //добавление перемещения из леса к озеру
        forest.getNeighbors().put("south", square);
        forest.getNeighbors().put("east", cave);
        cave.getNeighbors().put("west", forest);
        lake.getNeighbors().put("south", forest); //добавление перемещения от озера к лесу
        lake.getNeighbors().put("east", castle); //добавление перемещения от озера к замку
        castle.getNeighbors().put("west", lake); //добавление перемещения от замка к озеру

        forest.getItems().add(new Potion("Малое зелье", 5));
        forest.getItems().add(new Potion("Среднее зелье", 10));
        forest.setMonster(new Monster("Волк", 1, 8));

        //добавление инвентаря для комнат
        cave.getItems().add(new Potion("Зелье восстановления", 20));
        lake.getItems().add(new Potion("Зелье бессмертия", 100));

        state.setCurrent(square);
    }

    public void run() {
        System.out.println("DungeonMini (TEMPLATE). 'help' — команды.");
        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in))) {
            while (true) {
                System.out.print("> ");
                String line = in.readLine();
                if (line == null) break;
                line = line.trim();
                if (line.isEmpty()) continue;
                List<String> parts = Arrays.asList(line.split("\s+"));
                //String cmd = parts.getFirst().toLowerCase(Locale.ROOT);
                String cmd = parts.get(0).toLowerCase(Locale.ROOT);
                List<String> args = parts.subList(1, parts.size());
                Command c = commands.get(cmd);
                try {
                    if (c == null) throw new InvalidCommandException("Неизвестная команда: " + cmd);
                    c.execute(state, args);
                    state.addScore(1);
                } catch (InvalidCommandException e) {
                    System.out.println("Ошибка: " + e.getMessage());
                } catch (Exception e) {
                    System.out.println("Непредвиденная ошибка: " + e.getClass().getSimpleName() + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.out.println("Ошибка ввода/вывода: " + e.getMessage());
        }
    }
}
