package kz.aitu;

import kz.aitu.database.Database;
import kz.aitu.database.GameRecorder;
import kz.aitu.domain.FullGameDescription;
import kz.aitu.domain.GameCategory;
import kz.aitu.domain.User;
import kz.aitu.security.AccessDeniedException;
import kz.aitu.security.AccessManager;
import kz.aitu.security.Role;
import kz.aitu.service.GameService;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Scanner;

public class Main {
    private static final int BOARD_SIZE = 10;
    private static final String ROW_LABELS = "ABCDEFGHIJ";
    private static final int[] SHIP_SIZES = {5, 4, 3, 3, 2};
    private static final String DEFAULT_PLAYER_NAME = "player1";

    private enum AttackResult {
        MISS,
        HIT,
        ALREADY
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        Random random = new Random();

        try {
            runMenu(scanner, random);
        } finally {
            scanner.close();
        }
    }

    private static void runMenu(Scanner scanner, Random random) {
        Database database = null;
        GameRecorder recorder = null;
        try {
            database = Database.getInstance();
            recorder = new GameRecorder(database);
        } catch (IllegalStateException e) {
            System.err.println("Не удалось подключиться к базе данных: " + e.getMessage());
        }

        while (true) {
            System.out.println("\n=== Морской бой ===");
            System.out.println("1. Начать игру");
            System.out.println("2. Мои очки");
            System.out.println("3. Выход");
            System.out.print("Выберите пункт: ");
            String choice = scanner.nextLine().trim();

            if ("1".equals(choice)) {
                playGame(scanner, random, database);
            } else if ("2".equals(choice)) {
                showPlayerStats(recorder);
            } else if ("3".equals(choice)) {
                break;
            } else {
                System.out.println("Неверный пункт меню.");
            }
        }

        if (database != null) {
            try {
                database.close();
            } catch (SQLException e) {
                System.err.println("Ошибка при закрытии соединения с базой данных: " + e.getMessage());
            }
        }
    }

    private static void playGame(Scanner scanner, Random random, Database database) {
        GameRecorder recorder = null;
        GameService gameService = null;
        User playerUser = null;
        User managerUser = null;
        GameCategory category = null;
        int gameId = -1;

        if (database != null) {
            try {
                recorder = new GameRecorder(database);
                gameService = new GameService(recorder, new AccessManager());
                playerUser = recorder.createOrUpdateUser(DEFAULT_PLAYER_NAME, Role.PLAYER);
                managerUser = recorder.createOrUpdateUser("manager1", Role.MANAGER);
                category = recorder.createOrUpdateCategory("STANDARD");
                gameId = recorder.createGame(playerUser.getId(), category.getId(), DEFAULT_PLAYER_NAME);
            } catch (IllegalStateException e) {
                System.err.println("Не удалось подготовить данные игры: " + e.getMessage());
            }
        }

        Board playerBoard = new Board();
        playerBoard.placeShipsRandomly(random);

        Board botBoard = new Board();
        botBoard.placeShipsRandomly(random);

        BotAI botAI = new BotAI(random);

        System.out.println("Морской бой против бота");
        System.out.println("Ходы вводятся как буква (A-J) и число (1-10) — например A5.");
        while (true) {
            System.out.println();
            printBoardsSideBySide(playerBoard, botBoard);
            System.out.println();

            int[] target = readPlayerTarget(scanner, botBoard);
            AttackResult playerAttack = botBoard.attack(target[0], target[1]);
            saveShot(recorder, gameId, "PLAYER", target[0], target[1], playerAttack);
            if (playerAttack == AttackResult.HIT) {
                System.out.println("Вы попали!");
            } else if (playerAttack == AttackResult.MISS) {
                System.out.println("Вы промахнулись.");
            }

            if (botBoard.isAllSunk()) {
                System.out.println("\nПоздравляем — вы потопили все корабли бота!");
                recordWinner(recorder, gameId, "PLAYER");
                printFinalBoards(playerBoard, botBoard);
                break;
            }

            int[] botShot = botAI.nextShot();
            AttackResult botAttack = playerBoard.attack(botShot[0], botShot[1]);
            saveShot(recorder, gameId, "BOT", botShot[0], botShot[1], botAttack);
            String botCoord = formatCoordinate(botShot[0], botShot[1]);
            if (botAttack == AttackResult.HIT) {
                System.out.println("Бот попал в " + botCoord + ".");
            } else {
                System.out.println("Бот промахнулся в " + botCoord + ".");
            }

            if (playerBoard.isAllSunk()) {
                System.out.println("\nБот победил — все ваши корабли потоплены.");
                recordWinner(recorder, gameId, "BOT");
                printFinalBoards(playerBoard, botBoard);
                break;
            }
        }
        showAccessExamples(gameService, gameId, playerUser, managerUser);
    }

    private static void printFinalBoards(Board playerBoard, Board botBoard) {
        System.out.println();
        printBoardsSideBySide(playerBoard, botBoard);
    }

    private static int[] readPlayerTarget(Scanner scanner, Board botBoard) {
        while (true) {
            System.out.print("Ваш ход: ");
            String input = scanner.nextLine().trim().toUpperCase();
            if (input.isEmpty()) {
                continue;
            }

            char rowChar = input.charAt(0);
            int row = ROW_LABELS.indexOf(rowChar);
            if (row < 0) {
                System.out.println("Неверная буква — используйте A-J.");
                continue;
            }

            String numberPart = input.substring(1).trim();
            if (numberPart.isEmpty()) {
                System.out.println("Нужно указать число (1-10) после буквы.");
                continue;
            }

            int col;
            try {
                col = Integer.parseInt(numberPart) - 1;
            } catch (NumberFormatException e) {
                System.out.println("Число указано неверно. Используйте 1-10.");
                continue;
            }

            if (col < 0 || col >= BOARD_SIZE) {
                System.out.println("Число вне диапазона (1-10).");
                continue;
            }

            if (botBoard.isAlreadyShot(row, col)) {
                System.out.println("Вы уже стреляли по этой клетке.");
                continue;
            }

            return new int[]{row, col};
        }
    }

    private static void printBoardsSideBySide(Board playerBoard, Board botBoard) {
        String boardHeader = buildColumnHeader();
        System.out.printf("%-33s | %s%n", "Ваше поле", "Поле противника");
        System.out.printf("%-33s | %s%n", boardHeader, boardHeader);
        for (int row = 0; row < BOARD_SIZE; row++) {
            String playerLine = buildRowLine(playerBoard, row, false);
            String botLine = buildRowLine(botBoard, row, true);
            System.out.printf("%-33s | %s%n", playerLine, botLine);
        }
    }

    private static String buildColumnHeader() {
        StringBuilder header = new StringBuilder("   ");
        for (int col = 0; col < BOARD_SIZE; col++) {
            header.append(String.format("%2d ", col + 1));
        }
        return header.toString();
    }

    private static String buildRowLine(Board board, int row, boolean hideShips) {
        StringBuilder rowBuilder = new StringBuilder();
        rowBuilder.append(ROW_LABELS.charAt(row)).append("  ");
        for (int col = 0; col < BOARD_SIZE; col++) {
            rowBuilder.append(cellSymbol(board, row, col, hideShips)).append("  ");
        }
        return rowBuilder.toString();
    }

    private static void saveShot(GameRecorder recorder, int gameId, String shooter, int row, int col, AttackResult result) {
        if (recorder == null || gameId <= 0) {
            return;
        }
        try {
            recorder.recordShot(gameId, shooter, row, col, result.name());
        } catch (IllegalStateException e) {
            System.err.println("Не удалось записать выстрел: " + e.getMessage());
        }
    }

    private static void recordWinner(GameRecorder recorder, int gameId, String winner) {
        if (recorder == null || gameId <= 0) {
            return;
        }
        try {
            recorder.markFinished(gameId, winner);
        } catch (IllegalStateException e) {
            System.err.println("Не удалось обновить результат игры: " + e.getMessage());
        }
    }

    private static char cellSymbol(Board board, int row, int col, boolean hideShips) {
        boolean hit = board.isHit(row, col);
        boolean ship = board.hasShip(row, col);
        if (hit && ship) {
            return 'X';
        }
        if (hit) {
            return 'o';
        }
        if (ship && !hideShips) {
            return 'S';
        }
        return '~';
    }

    private static String formatCoordinate(int row, int col) {
        return ROW_LABELS.charAt(row) + String.valueOf(col + 1);
    }

    private static void showAccessExamples(GameService gameService, int gameId, User player, User manager) {
        if (gameService == null || gameId <= 0 || player == null || manager == null) {
            return;
        }
        System.out.println("\nПроверка доступа к описанию игры:");
        try {
            FullGameDescription desc = gameService.getFullGameDescription(gameId, player);
            System.out.println(desc.formatForDisplay());
        } catch (AccessDeniedException e) {
            System.out.println("PLAYER не имеет доступа: " + e.getMessage());
        }

        try {
            FullGameDescription desc = gameService.getFullGameDescription(gameId, manager);
            System.out.println("\nДоступ менеджера:\n" + desc.formatForDisplay());
        } catch (AccessDeniedException e) {
            System.out.println("MANAGER не имеет доступа: " + e.getMessage());
        }
    }

    private static void showPlayerStats(GameRecorder recorder) {
        if (recorder == null) {
            System.out.println("Нет доступа к базе данных.");
            return;
        }
        try {
            GameRecorder.PlayerStats stats = recorder.loadPlayerStats(DEFAULT_PLAYER_NAME);
            System.out.println("\nМои очки:");
            System.out.println("Игрок: " + stats.getPlayerName());
            System.out.println("Игр: " + stats.getTotalGames());
            System.out.println("Побед: " + stats.getWins());
            System.out.println("Поражений: " + stats.getLosses());
            System.out.println("Очки: " + stats.getPoints());
        } catch (IllegalStateException e) {
            System.out.println("Не удалось загрузить очки: " + e.getMessage());
        }
    }

    private static final class Board {
        private final boolean[][] ships = new boolean[BOARD_SIZE][BOARD_SIZE];
        private final boolean[][] hits = new boolean[BOARD_SIZE][BOARD_SIZE];
        private int remainingSegments = 0;

        void placeShipsRandomly(Random random) {
            for (int shipSize : SHIP_SIZES) {
                while (true) {
                    boolean horizontal = random.nextBoolean();
                    int row = random.nextInt(BOARD_SIZE - (horizontal ? 0 : shipSize - 1));
                    int col = random.nextInt(BOARD_SIZE - (horizontal ? shipSize - 1 : 0));
                    if (canPlaceShip(row, col, shipSize, horizontal)) {
                        placeShip(row, col, shipSize, horizontal);
                        break;
                    }
                }
            }
        }

        private boolean canPlaceShip(int row, int col, int size, boolean horizontal) {
            for (int offset = 0; offset < size; offset++) {
                int r = row + (horizontal ? 0 : offset);
                int c = col + (horizontal ? offset : 0);
                if (ships[r][c] || isAdjacentToShip(r, c)) {
                    return false;
                }
            }
            return true;
        }

        private boolean isAdjacentToShip(int row, int col) {
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    int nr = row + dr;
                    int nc = col + dc;
                    if (nr < 0 || nr >= BOARD_SIZE || nc < 0 || nc >= BOARD_SIZE) {
                        continue;
                    }
                    if (ships[nr][nc]) {
                        return true;
                    }
                }
            }
            return false;
        }

        private void placeShip(int row, int col, int size, boolean horizontal) {
            for (int offset = 0; offset < size; offset++) {
                int r = row + (horizontal ? 0 : offset);
                int c = col + (horizontal ? offset : 0);
                ships[r][c] = true;
            }
            remainingSegments += size;
        }

        AttackResult attack(int row, int col) {
            if (hits[row][col]) {
                return AttackResult.ALREADY;
            }
            hits[row][col] = true;
            if (ships[row][col]) {
                remainingSegments--;
                remainingSegments = Math.max(remainingSegments, 0);
                return AttackResult.HIT;
            }
            return AttackResult.MISS;
        }

        boolean isAlreadyShot(int row, int col) {
            return hits[row][col];
        }

        boolean isHit(int row, int col) {
            return hits[row][col];
        }

        boolean hasShip(int row, int col) {
            return ships[row][col];
        }

        boolean isAllSunk() {
            return remainingSegments == 0;
        }
    }

    private static final class BotAI {
        private final List<int[]> targets = new ArrayList<>();

        BotAI(Random random) {
            for (int row = 0; row < BOARD_SIZE; row++) {
                for (int col = 0; col < BOARD_SIZE; col++) {
                    targets.add(new int[]{row, col});
                }
            }
            Collections.shuffle(targets, random);
        }

        int[] nextShot() {
            return targets.remove(targets.size() - 1);
        }
    }
}
