package com.icewolf.otcplus.cash;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

abstract class TillPanel extends AbstractContainerScreen<TillMenu> {
    private boolean staff, funds;
    private long pendingReturn;
    private String currency;
    private int page;
    private boolean requests;
    private String confirm = "";
    private int pendingCount;
    private ListTag rows;
    // Incoming state packets replace the tag. Never format the same receipt each frame.
    private CompoundTag widgetView, formattedView;
    private String balanceLabel, saleLabel, rateLabel;
    private String[] parts;
    private void manage(String id,int op) {
        confirm = "";
        TillNetwork.send(new TillNetwork.Request(menu.containerId,-2,id,op));
    }

    TillPanel(TillMenu menu,Inventory inv,Component title,net.minecraft.resources.ResourceLocation atlas) {
        super(menu,inv,title);
        this.atlas = atlas;
        imageWidth = 256;
        imageHeight = 202;
    }
    private ListTag members() { return menu.view.getList(requests ? "requests" : "members",Tag.TAG_COMPOUND); }
    private int maxPage() { return Math.max(0,(members().size()-1)/4); }
    private final net.minecraft.resources.ResourceLocation atlas;
    private static final int INK = 0xff382116, PAPER = 0xffffe8be;
    private void sprite(GuiGraphics g,int x,int y,int u,int v,int w,int h) {
        g.blit(atlas,x,y,(float)u,(float)v,w,h,512,256);
    }
    private void button(int x,int y,int w,String label,Runnable run) {
        widget(x,y,w,label,-1,run);
    }
    private void widget(int x,int y,int w,String label,int coin,Runnable run) {
        boolean card = coin >= 0;
        var button = new Button(leftPos+x,topPos+y,w,card?44:22,Component.literal(label),
                b -> run.run(),supplier -> supplier.get()) {
            @Override public void renderWidget(GuiGraphics g,int mx,int my,float partial) {
                int l=getX(), t=getY();
                boolean hover = isHoveredOrFocused();
                if (card) {
                    sprite(g,l,t,hover?44:0,204,44,44);
                    sprite(g,l+10,t+3,203+coin*24,204,24,25);
                } else {
                    int v=hover?228:204;
                    sprite(g,l,t,90,v,w-5,22);
                    sprite(g,l+w-5,t,197,v,5,22);
                }
                centered(g,label,l+w/2,t+(card?27:w>100?4:5),w-6,card?1.05f:(w>100 ? 1.15f : 1f),INK);
            }
        };
        if (card) button.setTooltip(Tooltip.create(Component.literal(currency != null && currency.startsWith("sdm:")
                ? "面额 "+label+"   单击领 "+label+" 到钱包，Shift + 单击领一组"
                : "面额 "+label+"   单击取 1 枚，Shift + 单击取 1 组")));
        addRenderableWidget(button);
    }

    private void centered(GuiGraphics g,String label,int cx,int y,int width,float size,int color) {
        int span = Math.min(width,Math.round(font.width(label)*size));
        fit(g,label,cx-span/2,y,width,size,color);
    }
    private void fit(GuiGraphics g,String label,int x,int y,int width,float size,int color) {
        float scale = Math.min(size,(float)width/Math.max(1,font.width(label)));
        g.pose().pushPose();
        g.pose().translate(x,y+(size-scale)*4,0);
        g.pose().scale(scale,scale,1);
        text(g,label,0,0,color);
        g.pose().popPose();
    }
    private void send(int action) {
        TillNetwork.send(new TillNetwork.Request(menu.containerId,action,currency,action>0 && hasShiftDown()?1:0));
    }
    private void show(boolean members, boolean account) {
        staff = members;
        funds = account;
        formattedView = null;
        requests = false;
        page = 0;
        pendingReturn = 0;
        confirm = "";
        menu.status = "";
        rebuildWidgets();
    }

    private void adjustReserve(int delta) {
        pendingReturn = 0;
        menu.status = "";
        TillNetwork.send(new TillNetwork.Request(menu.containerId, -3, currency, delta, 0));
        rebuildWidgets();
    }

    private void returnFunds() {
        long value = menu.view.getLong("fund");
        if (value <= 0 || currency.isEmpty()) return;
        menu.status = "";
        if (pendingReturn == value) {
            TillNetwork.send(new TillNetwork.Request(menu.containerId, -3, currency, 0, value));
            pendingReturn = 0;
        } else pendingReturn = value;
        rebuildWidgets();
    }

    @Override protected void init() {
        super.init();
        button(228,7,18,"×",this::onClose);
        widgetView = menu.view;
        currency = menu.view.getString("currency");
        pendingCount = menu.view.getList("requests",10).size();
        rows = staff ? members() : null;
        if (menu.view.getInt("id") > 0) {
            if (menu.view.getBoolean("owner"))
                button(120,7,43,funds ? "钱箱" : "公款", () -> show(false, !funds));
            button(166,7,57,staff ? "返回钱箱" : "店员管理", () -> show(!staff, false));
        }
        if (funds) {
            if (!currency.isEmpty()) {
                if (menu.view.getInt("reserve") >= 5) button(148,85,43,"-5%", () -> adjustReserve(-5));
                if (menu.view.getInt("rate") >= 5) button(195,85,43,"+5%", () -> adjustReserve(5));
                if (menu.view.getLong("fund") > 0) button(148,148,90, pendingReturn > 0 ? "确认" : "转回个人余额", this::returnFunds);
            }
            return;
        }
        if (!staff) {
            // SDM 钱包同样显示面额按钮：点了不是发 oTc 币，而是把等额存进/领进 SDM 钱包
            if (Currency.OTC.equals(currency) || currency.startsWith("sdm:")) {
                for (int i = 0; i < Payments.VALUES.length; i++) {
                    int face = Payments.VALUES[i];
                    widget(13+46*i,115,44,""+face,i,() -> send(face));
                }
            }
            if (currency.isEmpty()) return;
            if (currency.startsWith("sdm:")) {
                button(15,162,111,"钱包全部存入",() -> send(-1));
                button(130,162,111,"全部领到钱包",() -> send(0));
            } else {
                button(15,162,111,"全部存入",() -> send(-1));
                button(130,162,111,"全部取出",() -> send(0));
            }
            return;
        }
        page = Math.min(page,maxPage());
        button(182,35,28,"<",() -> {page = Math.max(0,page-1); rebuildWidgets();});
        button(215,35,28,">",() -> {page = Math.min(maxPage(),page+1); rebuildWidgets();});
        if (!menu.view.getBoolean("owner")) return;
        button(11,35,96,requests ? "返回成员" : "申请 ("+menu.view.getList("requests",10).size()+")",() -> {
            requests = !requests; page = 0; confirm = ""; rebuildWidgets();
        });
        for (int i=0; i<4 && page*4+i<rows.size(); i++) {
            String id = rows.getCompound(page*4+i).getString("uuid");
            int y = 63+30*i;
            if (requests) {
                button(128,y,52,"同意",()->manage(id,101));
                button(186,y,52,"拒绝",()->manage(id,102));
            } else if (page*4+i != 0) {
                button(105,y,20,"-",()->manage(id,hasShiftDown() ? -5 : -1));
                button(157,y,20,"+",()->manage(id,hasShiftDown() ? 5 : 1));
                button(182,y,58,confirm.equals(id)?"确认移除":"移除",()->{
                    if (confirm.equals(id)) manage(id,103);
                    else { confirm=id; rebuildWidgets(); }
                });
            }
        }
    }
    @Override protected void containerTick() {
        if (widgetView == menu.view) return;
        widgetView = menu.view;
        if (funds) {
            if (!menu.view.getBoolean("owner") || menu.view.getInt("id") <= 0) {
                show(false, false);
                return;
            }
            if (!currency.equals(menu.view.getString("currency"))
                    || pendingReturn != menu.view.getLong("fund")) pendingReturn = 0;
            rebuildWidgets();
            return;
        }
        if (!currency.equals(menu.view.getString("currency")) || (staff && (!rows.equals(members()) || pendingCount != menu.view.getList("requests",10).size()))) rebuildWidgets();
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
        sprite(g,leftPos,topPos,staff || funds ? 256 : 0,0,256,202);
        if (funds) sprite(g,leftPos+12,topPos+34,12,34,232,43);
    }
    private void text(GuiGraphics g,String s,int x,int y,int color) { g.drawString(font,s,x,y,color,false); }
    private void amber(GuiGraphics g,String s,int x,int width) {
        fit(g,s,x-1,54,width,1.85f,0xff71380c);
        fit(g,s,x,53,width,1.85f,0xffffb632);
    }
    private void receipt(GuiGraphics g,CompoundTag v) {
        long sale=v.getLong("lastSale");
        centered(g,saleLabel,44,85,56,1,INK);
        if (sale<=0) {
            centered(g,v.getInt("id")<0?"个人钱箱":"暂无订单",159,85,152,1,INK);
            return;
        }
        int step=162/parts.length;
        for(int i=0;i<parts.length;i++) {
            int x=79+i*step;
            if(i>0) centered(g,"+",x,85,7,1,0xff936039);
            centered(g,parts[i],x+step/2,85,step-9,1,INK);
        }
    }
    private void renderFund(GuiGraphics g, CompoundTag v) {
        if (formattedView != v) {
            long cents = v.getLong("fund");
            balanceLabel = String.format(java.util.Locale.ROOT,"%,d.%02d",cents/100,cents%100);
            formattedView = v;
        }
        int rate = v.getInt("reserve"), owner = v.getInt("rate");
        text(g, "餐厅公款", 29, 41, PAPER);
        amber(g, balanceLabel, 29, 125);
        text(g, "留存比例", 180, 41, PAPER);
        amber(g, rate+"%", 180, 50);
        text(g, "调整公款比例", 19, 90, INK);
        int[] shares = {rate, owner, 100 - rate - owner};
        String[] labels = {"公款", "店主", "店员"};
        int[] colors = {0xFFF4AF32, 0xFFA26742, 0xFF598A78};
        for (int i = 0; i < 3; i++) {
            int x = 19 + i*74;
            g.fill(x, 125, x+6, 131, 0xFF795435);
            g.fill(x+1, 126, x+5, 130, colors[i]);
            fit(g, labels[i] + " " + shares[i] + "%", x+9, 123, 59, .98f, INK);
        }
        g.fill(19,113,237,120,0xFF795435);
        int x = 20 + 216*rate/100, y = 20 + 216*(rate+owner)/100;
        if (x > 20) g.fill(20,114,x,119,colors[0]);
        if (y > x) g.fill(x,114,y,119,colors[1]);
        if (y < 236) g.fill(y,114,236,119,colors[2]);
        g.fill(18,140,238,141,0xFFC2976C);
        text(g, "当前币种",19,148,INK);
        String unit = currency;
        if (Currency.OTC.equals(currency)) unit = "OTC";
        else if (currency.startsWith("sdm:")) unit = "SDM 钱包";
        else if (currency.startsWith("item:")) {
            var item = Currency.resolve(currency.substring(5));
            if (item != null) unit = item.getDescription().getString();
        }
        fit(g,unit,19,161,120,.95f,INK);
        String hint = pendingReturn > 0 ? "再次确认，将该币种全部公款转回店主余额"
                : currency.isEmpty() ? "当前货币不可用" : menu.status.isEmpty()
                ? "购买经营升级时优先使用公款" : menu.status;
        centered(g,hint,128,179,222,.95f,INK);
    }

    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {
        CompoundTag v = menu.view;
        int id = v.getInt("id");
        String name = v.getString("restaurantName");
        String label = id < 0 ? "个人钱箱" : name.isBlank() ? "餐厅 #" + id : name;
        int width = v.getBoolean("owner") && id > 0 ? 69 : 113;
        if (font.width(label) > width) label = font.plainSubstrByWidth(label, width - font.width("…")) + "…";
        fit(g,label,48,12,width,1.25f,PAPER);
        if (funds) {
            renderFund(g, v);
            return;
        }
        if (!staff) {
            if (formattedView != v) {
                long cents = v.getLong("balance");
                balanceLabel = String.format(java.util.Locale.ROOT,"%,d.%02d",cents/100,cents%100);
                rateLabel = v.getInt("rate")+"%";
                long sale = v.getLong("lastSale");
                saleLabel = sale>0 ? "上一单 "+sale : "上一单";
                parts = Receipt.lines(sale,v.getLong("customerTip"),v.getLong("maidTip"),v.getBoolean("showMaid"));
                formattedView = v;
            }
            text(g,"我的余额",34,41,PAPER);
            amber(g,balanceLabel,34,123);
            text(g,"分红",184,41,PAPER);
            amber(g,rateLabel,184,47);
            receipt(g,v);
            if (Currency.OTC.equals(currency)) {
                centered(g,"单击取一枚   Shift + 单击取一组",128,103,121,1,INK);
            } else if (currency.startsWith("sdm:")) {
                centered(g,"SDM 钱包   点击面额领到钱包",128,103,210,1,INK);
            } else {
                centered(g,currency.isEmpty()?"货币不可用，订单由本体发放":"自定义货币",128,103,121,1,INK);
                centered(g,currency,128,143,220,1,INK);
                if (currency.startsWith("item:")) {
                    var item = Currency.resolve(currency.substring(5));
                    if (item != null) g.renderItem(new ItemStack(item),120,119);
                }
            }
        } else {
            centered(g,(page+1)+" / "+(maxPage()+1),142,41,63,1,INK);
            if (members().isEmpty()) text(g,"暂无申请",103,102,INK);
            for (int i=0;i<4 && page*4+i<members().size();i++) {
                var member=members().getCompound(page*4+i);
                int y=63+30*i;
                boolean boss = !requests && page*4+i == 0;
                text(g,font.plainSubstrByWidth((boss?"店主 ":"")+member.getString("name"),88),14,y+6,INK);
                if (!requests) text(g,member.getInt("rate")+"%",128,y+6,INK);
            }
        }
        String status = menu.status.isEmpty()
                ? (staff ? (v.getBoolean("owner") && !requests ? "Shift 调整 5% · 公款 " + v.getInt("reserve") + "% · 余下归店主" : "")
                    : v.getBoolean("other") ? "其他币种余额已保留" : "")
                : menu.status;
        if(!status.isEmpty()) centered(g,status,128,staff?181:185,225,.92f,INK);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        super.render(g,mx,my,partial);
        int x=mx-leftPos,y=my-topPos;
        if (menu.view.getInt("id")>0 && x>=12 && x<(menu.view.getBoolean("owner") ? 120 : 166) && y>=8 && y<29)
        {
            String name = menu.view.getString("restaurantName");
            String prefix = name.isBlank() ? "" : name + " · ";
            g.renderTooltip(font,Component.literal(prefix + "绑定的打单机编号 #" + menu.view.getInt("id")),mx,my);
        }
    }
}
