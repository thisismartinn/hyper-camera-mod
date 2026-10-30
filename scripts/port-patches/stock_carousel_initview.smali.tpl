.method public final initView(Landroid/view/View;)V
    .locals 7
    const/4 v0, 0x2
    const-string/jumbo v1, "v"
    invoke-static {p1, v1}, Lwv/l;->h(Ljava/lang/Object;Ljava/lang/String;)V
    invoke-super {p0, p1}, Lcom/xiaomi/camera/base/ui/fragments/e;->initView(Landroid/view/View;)V
    sget-boolean v1, LPe/b;->j:Z
    sget-object v1, LPe/b$b;->a:LPe/b;
    invoke-virtual {v1}, Ljava/lang/Object;->getClass()Ljava/lang/Class;
    invoke-static {}, LPe/b;->Y()Z
    move-result v1
    const v2, @@legendary_selector_root@@
    invoke-virtual {p1, v2}, Landroid/view/View;->findViewById(I)Landroid/view/View;
    move-result-object v2
    check-cast v2, Landroid/widget/LinearLayout;
    iput-object v2, p0, Lc6/d;->b:Landroid/widget/LinearLayout;
    const v2, @@legendary_selector_view_layout@@
    invoke-virtual {p1, v2}, Landroid/view/View;->findViewById(I)Landroid/view/View;
    move-result-object v2
    check-cast v2, Landroid/widget/LinearLayout;
    iput-object v2, p0, Lc6/d;->c:Landroid/widget/LinearLayout;
    const v2, @@legendary_selector_title@@
    invoke-virtual {p1, v2}, Landroid/view/View;->findViewById(I)Landroid/view/View;
    move-result-object v2
    check-cast v2, Landroid/widget/TextView;
    invoke-static {}, Lg2/a;->a()Lr2/o1;
    move-result-object v5
    const-class v6, Lr2/C;
    invoke-virtual {v5, v6}, LXh/b;->x(Ljava/lang/Class;)Ljava/lang/Object;
    move-result-object v5
    check-cast v5, Lr2/C;
    if-eqz v5, :cond_title
    invoke-virtual {v5}, Lr2/C;->getDisplayTitleString()I
    move-result v3
    invoke-virtual {v2, v3}, Landroid/widget/TextView;->setText(I)V
    :cond_title
    const v2, @@leica_information_image@@
    invoke-virtual {p1, v2}, Landroid/view/View;->findViewById(I)Landroid/view/View;
    move-result-object v2
    check-cast v2, Landroid/widget/ImageView;
    invoke-virtual {v2, p0}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V
    iput-object v2, p0, Lc6/d;->e:Landroid/widget/ImageView;
    const v2, @@legendary_selector_title_sub@@
    invoke-virtual {p1, v2}, Landroid/view/View;->findViewById(I)Landroid/view/View;
    move-result-object v2
    check-cast v2, Landroid/widget/TextView;
    const/4 v3, 0x0
    if-eqz v1, :cond_0
    const-string v4, ""
    invoke-virtual {v2, v4}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V
    iget-object v2, p0, Lc6/d;->e:Landroid/widget/ImageView;
    if-eqz v2, :cond_1
    invoke-virtual {v2, v3}, Landroid/widget/ImageView;->setVisibility(I)V
    goto :goto_0
    :cond_0
    const-string v4, ""
    invoke-virtual {v2, v4}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V
    iget-object v2, p0, Lc6/d;->e:Landroid/widget/ImageView;
    if-eqz v2, :cond_1
    const/16 v4, 0x8
    invoke-virtual {v2, v4}, Landroid/widget/ImageView;->setVisibility(I)V
    :cond_1
    :goto_0
    const v2, @@legendary_selector_recyclerview@@
    invoke-virtual {p1, v2}, Landroid/view/View;->findViewById(I)Landroid/view/View;
    move-result-object p1
    check-cast p1, Landroidx/recyclerview/widget/RecyclerView;
    iput-object p1, p0, Lc6/d;->d:Landroidx/recyclerview/widget/RecyclerView;
    invoke-static {}, Lg2/a;->a()Lr2/o1;
    move-result-object p1
    const-class v2, Lr2/C;
    invoke-virtual {p1, v2}, LXh/b;->x(Ljava/lang/Class;)Ljava/lang/Object;
    move-result-object p1
    check-cast p1, Lr2/C;
    iput-object p1, p0, Lc6/d;->a:Lr2/C;
    if-eqz p1, :cond_c
    invoke-virtual {p1}, Lcom/android/camera/data/data/c;->isEmpty()Z
    move-result p1
    if-eqz p1, :cond_2
    goto/16 :goto_7
    :cond_2
    iget-object p1, p0, Lc6/d;->a:Lr2/C;
    const-string v2, "getItems(...)"
    if-nez p1, :cond_3
    :goto_1
    move v5, v3
    goto :goto_4
    :cond_3
    const/16 v4, 0x100
    invoke-virtual {p1, v4}, Lcom/android/camera/data/data/c;->getComponentValue(I)Ljava/lang/String;
    move-result-object v4
    invoke-virtual {p1}, Lr2/C;->getItems()Ljava/util/List;
    move-result-object p1
    invoke-static {p1, v2}, Lwv/l;->g(Ljava/lang/Object;Ljava/lang/String;)V
    invoke-interface {p1}, Ljava/util/List;->iterator()Ljava/util/Iterator;
    move-result-object p1
    move v5, v3
    :goto_2
    invoke-interface {p1}, Ljava/util/Iterator;->hasNext()Z
    move-result v6
    if-eqz v6, :cond_5
    invoke-interface {p1}, Ljava/util/Iterator;->next()Ljava/lang/Object;
    move-result-object v6
    check-cast v6, Lcom/android/camera/data/data/d;
    iget-object v6, v6, Lcom/android/camera/data/data/d;->r:Ljava/lang/String;
    invoke-static {v6, v4}, Lwv/l;->c(Ljava/lang/Object;Ljava/lang/Object;)Z
    move-result v6
    if-eqz v6, :cond_4
    goto :goto_3
    :cond_4
    add-int/lit8 v5, v5, 0x1
    goto :goto_2
    :cond_5
    const/4 v5, -0x1
    :goto_3
    if-gez v5, :cond_6
    goto :goto_1
    :cond_6
    :goto_4
    invoke-virtual {p0}, Landroidx/fragment/app/Fragment;->getContext()Landroid/content/Context;
    move-result-object p1
    if-eqz p1, :cond_7
    new-instance v4, Lc6/g;
    iget-object v6, p0, Lc6/d;->a:Lr2/C;
    invoke-static {v6}, Lwv/l;->e(Ljava/lang/Object;)V
    invoke-virtual {v6}, Lr2/C;->getItems()Ljava/util/List;
    move-result-object v6
    invoke-static {v6, v2}, Lwv/l;->g(Ljava/lang/Object;Ljava/lang/String;)V
    invoke-direct {v4, v5, p1, v6, v1}, Lc6/g;-><init>(ILandroid/content/Context;Ljava/util/List;Z)V
    goto :goto_5
    :cond_7
    const/4 v4, 0x0
    :goto_5
    invoke-static {v4}, Lwv/l;->e(Ljava/lang/Object;)V
    new-instance p1, LE1/C1;
    invoke-direct {p1, p0}, LE1/C1;-><init>(Ljava/lang/Object;)V
    iput-object p1, v4, Lc6/g;->e:LE1/C1;
    iget-object p1, p0, Lc6/d;->d:Landroidx/recyclerview/widget/RecyclerView;
    if-eqz p1, :cond_8
    new-instance v1, Landroidx/recyclerview/widget/LinearLayoutManager;
    invoke-virtual {p1}, Landroid/view/View;->getContext()Landroid/content/Context;
    move-result-object v2
    invoke-direct {v1, v2, v3, v3}, Landroidx/recyclerview/widget/LinearLayoutManager;-><init>(Landroid/content/Context;IZ)V
    invoke-virtual {p1, v1}, Landroidx/recyclerview/widget/RecyclerView;->setLayoutManager(Landroidx/recyclerview/widget/RecyclerView$LayoutManager;)V
    new-instance v1, Lc6/e;
    invoke-direct {v1}, Landroidx/recyclerview/widget/RecyclerView$n;-><init>()V
    invoke-virtual {p1, v1}, Landroidx/recyclerview/widget/RecyclerView;->addItemDecoration(Landroidx/recyclerview/widget/RecyclerView$n;)V
    new-instance v1, LM9/C;
    invoke-direct {v1, v0, p1, v4}, LM9/C;-><init>(ILjava/lang/Object;Ljava/lang/Object;)V
    invoke-virtual {p1, v1}, Landroid/view/View;->post(Ljava/lang/Runnable;)Z
    :cond_8
    iget-object p1, p0, Lc6/d;->b:Landroid/widget/LinearLayout;
    if-eqz p1, :cond_b
    iget-object v1, p0, Lcom/xiaomi/camera/base/ui/fragments/e;->TAG:Ljava/lang/String;
    new-array v2, v3, [Ljava/lang/Object;
    const-string v4, "playEnterAnimation"
    invoke-static {v1, v4, v2}, Lcom/android/camera/log/Log;->d(Ljava/lang/String;Ljava/lang/String;[Ljava/lang/Object;)V
    const/high16 v1, 0x3f800000    # 1.0f
    invoke-virtual {p1, v1}, Landroid/view/View;->setAlpha(F)V
    invoke-virtual {p1}, Landroid/view/View;->getBackground()Landroid/graphics/drawable/Drawable;
    move-result-object v1
    if-eqz v1, :cond_9
    invoke-virtual {v1, v3}, Landroid/graphics/drawable/Drawable;->setAlpha(I)V
    :cond_9
    invoke-virtual {p1}, Landroid/view/ViewGroup;->getChildCount()I
    move-result v1
    :goto_6
    if-ge v3, v1, :cond_a
    invoke-virtual {p1, v3}, Landroid/view/ViewGroup;->getChildAt(I)Landroid/view/View;
    move-result-object v2
    const/4 v4, 0x0
    invoke-virtual {v2, v4}, Landroid/view/View;->setAlpha(F)V
    add-int/lit8 v3, v3, 0x1
    goto :goto_6
    :cond_a
    new-instance v1, LX/h;
    const/4 v2, 0x2
    invoke-direct {v1, v2, p1, p0}, LX/h;-><init>(ILjava/lang/Object;Ljava/lang/Object;)V
    invoke-virtual {p1, v1}, Landroid/view/View;->post(Ljava/lang/Runnable;)Z
    :cond_b
    :cond_c
    :goto_7
    return-void
.end method
