package automationGame.command;

import automationGame.ItemAmounts;
import automationGame.Milestone;
import automationGame.MilestoneRegistry;
import automationGame.Progression;
import automationGame.Research;

/** Commands about the campaign: progress, milestones, research, contracts, stockpile, guide. */
public final class CampaignCommands {
    private CampaignCommands() {}

    static void register(CommandRegistry r) {
        r.add(new Progress());
        r.add(new Milestones());
        r.add(new ResearchCmd());
        r.add(new Contracts());
        r.add(new StockpileCmd());
        r.add(new Guide());
    }

    static final class Progress extends Command {
        Progress() {
            super("progress", "", "campaign overview: stockpile, milestone, research, contract", 0);
        }

        @Override
        public boolean run(CommandContext ctx) {
            ctx.println(ctx.campaign().status(ctx.factory()));
            return true;
        }
    }

    static final class Milestones extends Command {
        Milestones() {
            super("milestones", "", "list all milestones and their status", 0);
        }

        @Override
        public boolean run(CommandContext ctx) {
            Progression p = ctx.campaign();
            int i = 0;
            for (Milestone m : MilestoneRegistry.all()) {
                i++;
                String mark = p.milestones().isCompleted(m.getId()) ? "[x]"
                        : (p.milestones().current() == m ? "[>]" : "[ ]");
                ctx.println(mark + " " + i + ". " + m.getName() + " - ship " + m.getRequires().describe());
                if (p.milestones().current() == m) {
                    for (String[] row : p.milestones().currentProgress(ctx.factory())) {
                        ctx.println("      " + ItemAmounts.describeKey(row[0]) + " " + row[1] + "/" + row[2]);
                    }
                }
            }
            if (p.milestones().isVictory()) ctx.println("All milestones complete - campaign won.");
            return true;
        }
    }

    /** {@code research [list | <id> | info <id> | queue | cancel | clear]} */
    static final class ResearchCmd extends Command {
        ResearchCmd() {
            super("research", "[list | <id> | info <id> | queue | cancel | clear]",
                    "show the tree / start a research (a second id is queued) / show, cancel or clear", 0);
        }

        @Override
        public boolean run(CommandContext ctx) {
            Research r = ctx.campaign().research();
            String sub = ctx.blank(0) ? "list" : ctx.arg(0);
            switch (sub) {
                case "list" -> ctx.println(r.tree());
                case "queue" -> ctx.println(r.queued().isEmpty() ? "Research queue is empty."
                        : "Research queue: " + String.join(", ", r.queued()));
                case "cancel" -> {
                    r.cancel();
                    ctx.println("Research cancelled (progress is kept)" + (r.isActive() ? "; now researching "
                            + r.active().getName() : "."));
                }
                case "clear" -> {
                    r.clearQueue();
                    ctx.println("Research queue cleared.");
                }
                case "info" -> {
                    if (ctx.blank(1)) throw new CommandException("Usage: research info <id>");
                    ctx.println(r.describe(ctx.arg(1)));
                }
                default -> ctx.println(r.isActive() && !r.active().getId().equals(sub) ? r.queue(sub) : r.start(sub));
            }
            return true;
        }
    }

    static final class Contracts extends Command {
        Contracts() {
            super("contracts", "", "show the current contract", 0);
        }

        @Override
        public boolean run(CommandContext ctx) {
            ctx.println(ctx.campaign().contracts().status(ctx.factory()));
            return true;
        }
    }

    static final class StockpileCmd extends Command {
        StockpileCmd() {
            super("stockpile", "", "show your building materials", 0);
        }

        @Override
        public boolean run(CommandContext ctx) {
            ctx.println(ctx.factory().getStockpile().summary());
            return true;
        }
    }

    static final class Guide extends Command {
        Guide() {
            super("guide", "", "explain depot, stockpile, lab and the campaign", 0);
        }

        @Override
        public boolean run(CommandContext ctx) {
            ctx.println(Progression.GUIDE);
            return true;
        }
    }
}
