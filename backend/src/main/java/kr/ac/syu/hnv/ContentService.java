package kr.ac.syu.hnv;

import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;
import kr.ac.syu.hnv.Model.*;
import kr.ac.syu.hnv.Requests.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ContentService {
    final Store db;
    final Clock clock;
    ContentService(Store db,Clock clock) { this.db=db; this.clock=clock; }
    public static Map<String,Object> map(Object... pairs) {
        var m=new LinkedHashMap<String,Object>();
        for(int i=0;i<pairs.length;i+=2) m.put((String)pairs[i],pairs[i+1]);
        return m;
    }
    static String text(String value) { return value==null?"":value; }
    static boolean blank(String s) { return s==null || s.isBlank(); }
    static long id(String raw) {
        if(raw==null || !raw.matches("[1-9][0-9]{0,18}")) throw ApiProblem.invalid("Invalid ID.");
        try { return Long.parseLong(raw); } catch(NumberFormatException e) { throw ApiProblem.invalid("Invalid ID."); }
    }
    static void version(long current,Long supplied) {
        if(supplied==null) throw ApiProblem.invalid("version is required.");
        if(supplied!=current) throw new ApiProblem(409,"VERSION_CONFLICT","This content has changed. Reload before saving.");
    }
    void touch(Content c) {
        // Always dirty the owner, even for relationship-only or same-value edits.
        Instant now=clock.instant(); c.updatedAt=now.isAfter(c.updatedAt)?now:c.updatedAt.plusNanos(1000);
    }
    boolean live(Content c) { return c!=null && c.deletedAt==null; }
    boolean visible(Member m) { return live(m) && m.isVisible; }
    boolean visible(Theme t) { return live(t) && t.isVisible; }
    boolean published(News n) { return live(n) && n.status==Status.PUBLISHED; }
    public <T extends Content> T content(Class<T> type,String raw,boolean lock) {
        T value=lock?db.lock(type,id(raw)):db.find(type,id(raw));
        if(!live(value)) throw ApiProblem.missing(); return value;
    }
    <T extends Content> T ref(Class<T> type,String raw) {
        T value=db.lock(type,id(raw));
        if(!live(value)) throw ApiProblem.invalid("A linked item does not exist or has been deleted.");
        return value;
    }
    Media image(String raw) { return raw==null?null:ref(Media.class,raw); }
    <T extends Content> List<T> refs(Class<T> type,List<String> ids) {
        if(ids==null) return new ArrayList<>();
        if(new HashSet<>(ids).size()!=ids.size()) throw ApiProblem.invalid("Duplicate linked IDs are not allowed.");
        // Consistent lock order prevents the common inverse-array deadlock.
        var values=new HashMap<String,T>(); ids.stream().sorted(Comparator.comparingLong(ContentService::id)).forEach(i->values.put(i,ref(type,i)));
        return new ArrayList<>(ids.stream().map(values::get).toList());
    }
    void month(String value) {
        try {
            if(value==null || !value.matches("[0-9]{4}-(0[1-9]|1[0-2])") || YearMonth.parse(value).isAfter(YearMonth.now(clock)))
                throw ApiProblem.invalid("issueMonth must be a valid month no later than the current Seoul month.");
        } catch(DateTimeException e) { throw ApiProblem.invalid("Invalid issueMonth."); }
    }
    void publishable(News n) {
        if(blank(n.summary)||blank(n.bodyMarkdown)) throw ApiProblem.invalid("Publishing requires summary and bodyMarkdown.");
    }
    public Map<String,Object> saveNews(String raw,NewsInput input,AdminAccount actor) {
        News n=raw==null?new News():content(News.class,raw,true);
        if(raw!=null) version(n.version,input.version()); else if(input.version()!=null) throw ApiProblem.invalid("Do not supply version on create.");
        month(input.issueMonth()); n.title=input.title(); n.summary=text(input.summary()); n.issueMonth=input.issueMonth();
        n.category=input.category(); n.bodyMarkdown=text(input.bodyMarkdown());
        n.coverImage=image(input.coverImageId());
        n.bodyImages.clear(); n.bodyImages.addAll(refs(Media.class,input.bodyImageIds()));
        n.members.clear(); n.members.addAll(refs(Member.class,input.memberIds()));
        n.themes.clear(); n.themes.addAll(refs(Theme.class,input.themeIds()));
        if(n.status==Status.PUBLISHED) publishable(n);
        if(raw==null) { n.createdBy=actor; n.createdAt=clock.instant(); db.save(n); }
        n.updatedBy=actor; touch(n); db.flush(); return news(n,true,true);
    }
    public Map<String,Object> status(String raw,StatusInput input,AdminAccount actor) {
        News n=content(News.class,raw,true); version(n.version,input.version());
        Status target=input.status();
        if(target!=n.status && !((n.status==Status.DRAFT && target==Status.PUBLISHED) || (n.status==Status.PUBLISHED && target==Status.HIDDEN) || (n.status==Status.HIDDEN && target==Status.PUBLISHED)))
            throw new ApiProblem(400,"INVALID_STATUS_TRANSITION","Allowed transitions are draft to published and published to/from hidden.");
        if(target==Status.PUBLISHED) { publishable(n); if(n.publishedAt==null) n.publishedAt=clock.instant(); }
        n.status=target; n.updatedBy=actor; touch(n); db.flush(); return news(n,true,true);
    }
    void url(String value,String kind) {
        if(blank(value)) return;
        try {
            URI uri=URI.create(value); String host=uri.getHost();
            if(!"https".equalsIgnoreCase(uri.getScheme()) || host==null || uri.getRawUserInfo()!=null) throw new IllegalArgumentException();
            host=host.toLowerCase(Locale.ROOT);
            if(kind.equals("linkedin") && !(host.equals("linkedin.com")||host.endsWith(".linkedin.com"))) throw new IllegalArgumentException();
            if(kind.equals("scholar") && (!(host.equals("scholar.google.com")||host.equals("scholar.google.co.kr")) || !"/citations".equals(uri.getPath()) || uri.getQuery()==null || Arrays.stream(uri.getQuery().split("&")).noneMatch(x->x.startsWith("user=")&&x.length()>5))) throw new IllegalArgumentException();
        } catch(IllegalArgumentException e) { throw ApiProblem.invalid("Invalid HTTPS "+kind+" profile URL."); }
    }
    String optional(String value) { return blank(value)?null:value; }
    public Map<String,Object> saveMember(String raw,MemberInput input) {
        Member m=raw==null?new Member():content(Member.class,raw,true);
        if(raw!=null) version(m.version,input.version()); else if(input.version()!=null) throw ApiProblem.invalid("Do not supply version on create.");
        if(input.isVisible() && blank(input.nameEn())) throw ApiProblem.invalid("A visible member requires nameEn.");
        url(input.websiteUrl(),"website"); url(input.linkedinUrl(),"linkedin"); url(input.googleScholarUrl(),"scholar");
        m.nameKo=input.nameKo(); m.nameEn=text(input.nameEn()); m.role=input.role(); m.membershipStatus=input.membershipStatus();
        m.bio=text(input.bio()); m.photo=image(input.photoId()); m.email=optional(input.email()); m.showEmail=input.showEmail();
        m.websiteUrl=optional(input.websiteUrl()); m.linkedinUrl=optional(input.linkedinUrl()); m.googleScholarUrl=optional(input.googleScholarUrl());
        m.researchKeywords.clear(); if(input.researchKeywords()!=null) m.researchKeywords.addAll(input.researchKeywords());
        m.sortOrder=input.sortOrder(); m.isVisible=input.isVisible();
        if(raw==null) { m.createdAt=clock.instant(); db.save(m); } touch(m); db.flush(); return member(m,true);
    }
    public Map<String,Object> saveTheme(String raw,ThemeInput input) {
        Theme t=raw==null?new Theme():content(Theme.class,raw,true);
        if(raw!=null) version(t.version,input.version()); else if(input.version()!=null) throw ApiProblem.invalid("Do not supply version on create.");
        if(input.isVisible() && (blank(input.summary())||blank(input.descriptionMarkdown()))) throw ApiProblem.invalid("A visible theme requires summary and descriptionMarkdown.");
        t.title=input.title(); t.summary=text(input.summary()); t.descriptionMarkdown=text(input.descriptionMarkdown());
        t.image=image(input.imageId()); t.members.clear(); t.members.addAll(refs(Member.class,input.memberIds()));
        t.sortOrder=input.sortOrder(); t.isVisible=input.isVisible();
        if(raw==null) { t.createdAt=clock.instant(); db.save(t); } touch(t); db.flush(); return theme(t,true,true);
    }
    public void delete(Class<? extends Content> type,String raw,long supplied) {
        Content c=content(type,raw,true); version(c.version,supplied); c.deletedAt=clock.instant(); touch(c); db.flush();
    }
    public Map<String,Object> saveSite(SiteInput input) {
        SiteSettings s=db.lock(SiteSettings.class,1); version(s.version,input.version());
        List<Theme> themes=refs(Theme.class,input.featuredThemeIds()); List<News> news=refs(News.class,input.featuredNewsIds());
        for(int i=0;i<themes.size();i++) if(!visible(themes.get(i))) throw field("featuredThemeIds["+i+"]","Choose a visible theme.");
        for(int i=0;i<news.size();i++) if(!published(news.get(i))) throw field("featuredNewsIds["+i+"]","Choose a published news item.");
        s.labName=input.labName(); s.affiliation=input.affiliation(); s.headline=input.headline(); s.introduction=input.introduction();
        s.heroImage=image(input.heroImageId()); s.heroImageAlt=text(input.heroImageAlt());
        s.featuredThemes.clear(); s.featuredThemes.addAll(themes); s.featuredNews.clear(); s.featuredNews.addAll(news);
        Instant now=clock.instant(); s.updatedAt=now.isAfter(s.updatedAt)?now:s.updatedAt.plusNanos(1000);
        db.flush(); return site(true);
    }
    ApiProblem field(String field,String message) { return new ApiProblem(400,"VALIDATION_FAILED",message,List.of(map("field",field,"message",message))); }
    public Map<String,Object> site(boolean admin) {
        SiteSettings s=db.find(SiteSettings.class,1);
        var m=map("labName",s.labName,"affiliation",s.affiliation,"headline",s.headline,"introduction",s.introduction,
            "heroImage",media(s.heroImage,false),"heroImageAlt",s.heroImageAlt,"version",s.version);
        if(admin) {
            m.put("heroImageId",live(s.heroImage)?s.heroImage.id.toString():null);
            m.put("featuredThemeIds",s.featuredThemes.stream().filter(this::live).map(x->x.id.toString()).toList());
            m.put("featuredNewsIds",s.featuredNews.stream().filter(this::live).map(x->x.id.toString()).toList());
            m.put("themes",s.featuredThemes.stream().filter(this::live).map(t->theme(t,true,false)).toList());
            m.put("news",s.featuredNews.stream().filter(this::live).map(n->news(n,true,false)).toList());
        }
        return m;
    }
    public Map<String,Object> media(Media a,boolean admin) {
        if(!live(a)) return null;
        var m=map("id",a.id.toString(),"url",a.url,"altText",a.altText,"sourceCredit",a.sourceCredit,
            "contentType",a.contentType,"sizeBytes",a.sizeBytes,"width",a.width,"height",a.height,"version",a.version);
        if(admin) m.put("inUse",!mediaUses(a).isEmpty()); return m;
    }
    public Map<String,Object> member(Member a,boolean admin) {
        var m=map("id",a.id.toString(),"nameKo",a.nameKo,"nameEn",a.nameEn,"role",a.role,"membershipStatus",a.membershipStatus,
            "bio",a.bio,"researchKeywords",new ArrayList<>(a.researchKeywords),"photo",media(a.photo,false),"version",a.version);
        var links=new LinkedHashMap<String,String>();
        if(!blank(a.websiteUrl)) links.put("websiteUrl",a.websiteUrl);
        if(!blank(a.linkedinUrl)) links.put("linkedinUrl",a.linkedinUrl);
        if(!blank(a.googleScholarUrl)) links.put("googleScholarUrl",a.googleScholarUrl);
        m.put("links",links);
        if(admin || (a.showEmail && !blank(a.email))) m.put("email",a.email);
        if(admin) { m.putAll(map("isVisible",a.isVisible,"showEmail",a.showEmail,"sortOrder",a.sortOrder,
            "photoId",live(a.photo)?a.photo.id.toString():null,"websiteUrl",a.websiteUrl,"linkedinUrl",a.linkedinUrl,
            "googleScholarUrl",a.googleScholarUrl,"updatedAt",a.updatedAt)); }
        return m;
    }
    public Map<String,Object> theme(Theme a,boolean admin,boolean details) {
        var m=map("id",a.id.toString(),"title",a.title,"summary",a.summary,"descriptionMarkdown",a.descriptionMarkdown,
            "image",media(a.image,false),"version",a.version);
        if(details) m.put("members",a.members.stream().filter(x->admin?live(x):visible(x)).map(x->member(x,admin)).toList());
        if(admin) m.putAll(map("isVisible",a.isVisible,"sortOrder",a.sortOrder,"imageId",live(a.image)?a.image.id.toString():null,
            "memberIds",a.members.stream().filter(this::live).map(x->x.id.toString()).toList(),"updatedAt",a.updatedAt));
        return m;
    }
    public Map<String,Object> news(News a,boolean admin,boolean details) {
        var m=map("id",a.id.toString(),"title",a.title,"summary",a.summary,"issueMonth",a.issueMonth,"category",a.category,
            "bodyMarkdown",a.bodyMarkdown,"coverImage",media(a.coverImage,false),"publishedAt",a.publishedAt,"version",a.version);
        if(details) {
            m.put("bodyImages",a.bodyImages.stream().filter(this::live).map(x->media(x,false)).toList());
            m.put("members",a.members.stream().filter(x->admin?live(x):visible(x)).map(x->member(x,admin)).toList());
            m.put("themes",a.themes.stream().filter(x->admin?live(x):visible(x)).map(x->theme(x,admin,false)).toList());
        }
        if(admin) m.putAll(map("status",a.status,"updatedAt",a.updatedAt,"coverImageId",live(a.coverImage)?a.coverImage.id.toString():null,
            "bodyImageIds",a.bodyImages.stream().filter(this::live).map(x->x.id.toString()).toList(),
            "memberIds",a.members.stream().filter(this::live).map(x->x.id.toString()).toList(),
            "themeIds",a.themes.stream().filter(this::live).map(x->x.id.toString()).toList()));
        return m;
    }
    public List<Map<String,Object>> mediaUses(Media a) {
        var uses=new ArrayList<Map<String,Object>>();
        SiteSettings site=db.find(SiteSettings.class,1);
        if(site.heroImage!=null && site.heroImage.id.equals(a.id)) uses.add(map("type","site-settings","id","1","title",site.labName));
        db.em().createQuery("select distinct n from News n left join n.bodyImages b where n.deletedAt is null and (n.coverImage.id=:id or b.id=:id)",News.class)
            .setParameter("id",a.id).getResultList().forEach(n->uses.add(map("type","news","id",n.id.toString(),"title",n.title,"status",n.status)));
        db.em().createQuery("select m from Member m where m.deletedAt is null and m.photo.id=:id",Member.class)
            .setParameter("id",a.id).getResultList().forEach(m->uses.add(map("type","members","id",m.id.toString(),"title",m.nameEn,"isVisible",m.isVisible)));
        db.em().createQuery("select t from Theme t where t.deletedAt is null and t.image.id=:id",Theme.class)
            .setParameter("id",a.id).getResultList().forEach(t->uses.add(map("type","themes","id",t.id.toString(),"title",t.title,"isVisible",t.isVisible)));
        return uses;
    }
    Comparator<News> newsOrder=Comparator.comparing((News n)->n.publishedAt,Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(n->n.id,Comparator.reverseOrder());
    Stream<News> publicNews() { return db.all(News.class,"News").stream().filter(this::published).sorted(newsOrder); }
    public Object page(List<?> items,int page,int size) {
        if(page<0 || size<1 || size>50) throw ApiProblem.invalid("page must be nonnegative and size between 1 and 50.");
        long start=(long)page*size;
        return map("items",start>=items.size()?List.of():items.subList((int)start,(int)Math.min(start+size,items.size())),
            "page",page,"size",size,"totalElements",items.size(),"totalPages",(items.size()+size-1)/size);
    }
    <E extends Enum<E>> E filter(Map<String,String> p,String key,Class<E> type) {
        String raw=p.get(key); if(blank(raw)) return null;
        try { return Enum.valueOf(type,raw); } catch(IllegalArgumentException e) { throw ApiProblem.invalid("Invalid "+key+" filter."); }
    }
    Boolean bool(Map<String,String> p,String key) {
        String raw=p.get(key); if(blank(raw)) return null;
        if(!raw.equals("true")&&!raw.equals("false")) throw ApiProblem.invalid("Invalid "+key+" filter.");
        return Boolean.valueOf(raw);
    }
    boolean search(String a,String b,String q) { return blank(q)||(text(a)+" "+text(b)).toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT)); }
    public Object list(String kind,boolean admin,Map<String,String> p,int page,int size) {
        String q=p.get("q"); if(q!=null&&q.length()>100) throw ApiProblem.invalid("q must be at most 100 characters.");
        if(kind.equals("news")) {
            Status status=filter(p,"status",Status.class); Category category=filter(p,"category",Category.class);
            String month=p.get("month"),year=p.get("year");
            if(!blank(month)&&!blank(year)) throw ApiProblem.invalid("month and year cannot be combined.");
            if(!blank(month)) month(month);
            if(!blank(year)&&!year.matches("[0-9]{4}")) throw ApiProblem.invalid("Invalid year.");
            var items=db.all(News.class,"News").stream().filter(this::live).filter(n->admin||published(n))
                .filter(n->!admin||status==null||n.status==status).filter(n->category==null||n.category==category)
                .filter(n->blank(month)||n.issueMonth.equals(month)).filter(n->blank(year)||n.issueMonth.startsWith(year+"-"))
                .filter(n->search(n.title,n.summary,q)).sorted(newsOrder).map(n->news(n,admin,false)).toList(); return page(items,page,size);
        }
        Boolean visible=bool(p,"isVisible");
        if(kind.equals("members")) {
            Role role=filter(p,"role",Role.class); Membership membership=filter(p,"membershipStatus",Membership.class);
            Membership selected=membership==null&&!admin?Membership.CURRENT:membership;
            var items=db.all(Member.class,"Member").stream().filter(this::live).filter(m->admin||visible(m))
                .filter(m->!admin||visible==null||m.isVisible==visible).filter(m->role==null||m.role==role)
                .filter(m->selected==null||m.membershipStatus==selected).filter(m->search(m.nameKo,m.nameEn,q))
                .sorted(Comparator.comparing((Member m)->m.role).thenComparingInt(m->m.sortOrder).thenComparing(m->m.id))
                .map(m->member(m,admin)).toList(); return page(items,page,size);
        }
        var items=db.all(Theme.class,"Theme").stream().filter(this::live).filter(t->admin||visible(t))
            .filter(t->!admin||visible==null||t.isVisible==visible).filter(t->search(t.title,t.summary,q))
            .sorted(Comparator.comparingInt((Theme t)->t.sortOrder).thenComparing(t->t.id)).map(t->theme(t,admin,false)).toList();
        return page(items,page,size);
    }
    public Object detail(String kind,String raw,boolean admin) {
        if(kind.equals("news")) { News n=content(News.class,raw,false); if(!admin&&!published(n)) throw ApiProblem.missing(); return news(n,admin,true); }
        if(kind.equals("members")) {
            Member m=content(Member.class,raw,false); if(!admin&&!visible(m)) throw ApiProblem.missing(); var dto=member(m,admin);
            if(!admin) {
                dto.put("themes",db.all(Theme.class,"Theme").stream().filter(this::visible).filter(t->t.members.contains(m)).map(t->theme(t,false,false)).toList());
                dto.put("news",publicNews().filter(n->n.members.contains(m)).limit(5).map(n->news(n,false,false)).toList());
            } return dto;
        }
        Theme t=content(Theme.class,raw,false); if(!admin&&!visible(t)) throw ApiProblem.missing(); var dto=theme(t,admin,true);
        if(!admin) dto.put("news",publicNews().filter(n->n.themes.contains(t)).limit(5).map(n->news(n,false,false)).toList()); return dto;
    }
    public Object archive() {
        var months=new TreeMap<String,Long>(Comparator.reverseOrder()); publicNews().forEach(n->months.merge(n.issueMonth,1L,Long::sum));
        return months.entrySet().stream().map(e->map("month",e.getKey(),"count",e.getValue())).toList();
    }
    public Object home() {
        SiteSettings s=db.find(SiteSettings.class,1); String month=publicNews().map(n->n.issueMonth).max(String::compareTo).orElse(null);
        var themes=new LinkedHashSet<Theme>(); s.featuredThemes.stream().filter(this::visible).forEach(themes::add);
        db.all(Theme.class,"Theme").stream().filter(this::visible).sorted(Comparator.comparingInt((Theme t)->t.sortOrder).thenComparing(t->t.id)).forEach(themes::add);
        var news=new LinkedHashSet<News>(); s.featuredNews.stream().filter(this::published).filter(n->n.issueMonth.equals(month)).forEach(news::add);
        publicNews().filter(n->n.issueMonth.equals(month)).forEach(news::add);
        return map("site",site(false),"themes",themes.stream().limit(3).map(t->theme(t,false,false)).toList(),"latestNewsMonth",month,
            "news",news.stream().limit(3).map(n->news(n,false,false)).toList());
    }
    public Object organization() {
        String[] labels={"Faculty","Postdoctoral researchers","PhD students","Master’s students","Integrated MS/PhD students","Undergraduate researchers"};
        var members=db.all(Member.class,"Member").stream().filter(this::visible).filter(m->m.membershipStatus==Membership.CURRENT)
            .sorted(Comparator.comparingInt((Member m)->m.sortOrder).thenComparing(m->m.id)).toList();
        var groups=Arrays.stream(Role.values()).map(r->map("role",r,"label",labels[r.ordinal()],"members",members.stream().filter(m->m.role==r).map(m->member(m,false)).toList())).toList();
        return map("labName",db.find(SiteSettings.class,1).labName,"groups",groups);
    }
    public Object dashboard() {
        var news=db.all(News.class,"News").stream().filter(this::live).toList();
        var members=db.all(Member.class,"Member").stream().filter(this::live).toList();
        var themes=db.all(Theme.class,"Theme").stream().filter(this::live).toList();
        var changes=new ArrayList<Map<String,Object>>();
        news.forEach(n->changes.add(map("id",n.id.toString(),"type","news","title",n.title,"updatedAt",n.updatedAt)));
        members.forEach(m->changes.add(map("id",m.id.toString(),"type","members","title",m.nameEn,"updatedAt",m.updatedAt)));
        themes.forEach(t->changes.add(map("id",t.id.toString(),"type","themes","title",t.title,"updatedAt",t.updatedAt)));
        changes.sort(Comparator.comparing(x->(Instant)x.get("updatedAt"),Comparator.reverseOrder()));
        return map("newsCount",news.size(),"memberCount",members.size(),"themeCount",themes.size(),"draftNewsCount",news.stream().filter(n->n.status==Status.DRAFT).count(),
            "recentChanges",changes.stream().limit(10).toList());
    }
}
