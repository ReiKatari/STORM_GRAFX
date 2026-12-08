#include	<compiler.h>
#include	<mousemng.h>
#include	<cpucore.h>
#include	<pccore.h>
#include	<io/iocore.h>
#include	<keystat.h>


// マウス ver0.28
// 一部のゲームでマウスデータを切り捨てるので正常な動かなくなる事がある
// それを救う為に 均等に移動データが伝わるようにしなければならない

static int mouseif_limitcounter = 0;
static int mouseif_test = 0;

void mouseif_sync(void) {

	// Flush any pending deltas directly without artificial interpolation lag
	mouseif.x += mouseif.rx;
	mouseif.y += mouseif.ry;
	mouseif.rx = 0;
	mouseif.ry = 0;

	mouseif.b = mousemng_getstat(&mouseif.sx, &mouseif.sy, 1);
	if (np2cfg.KEY_MODE == 3) {
		mouseif.b &= keystat_getmouse(&mouseif.sx, &mouseif.sy);
	}
	mouseif.x += mouseif.sx;
	mouseif.y += mouseif.sy;
	mouseif.sx = 0;
	mouseif.sy = 0;

#if defined(VAEG_FIX)
	mouseif.lastc = CPU_CLOCK + CPU_BASECLOCK - CPU_REMCLOCK;
#else
	mouseif.lastc = CPU_CLOCK + CPU_BASECLOCK + CPU_REMCLOCK;
#endif
	
	if (!(mouseif.upd8255.portc & 0x10)) {
		if (!nevent_iswork(NEVENT_MOUSE)) {
			nevent_set(NEVENT_MOUSE, mouseif.intrclock << mouseif.timing,
											mouseint, NEVENT_ABSOLUTE);
		}
	}
}

static void calc_mousexy(void) {

#if defined(VAEG_EXT)
	static UINT32	rapidlastc;
#endif

	UINT32	clk;
	SINT32	diff;

#if defined(VAEG_FIX)
	clk = CPU_CLOCK + CPU_BASECLOCK - CPU_REMCLOCK;
#else
	clk = CPU_CLOCK + CPU_BASECLOCK + CPU_REMCLOCK;
#endif
	diff = clk - mouseif.lastc;
	if (diff >= 2000) {
#if !defined(VAEG_EXT)
		mouseif.rapid ^= 0xa0;
#endif
		if (mouseif.rx != 0 || mouseif.ry != 0) {
			mouseif.x += mouseif.rx;
			mouseif.y += mouseif.ry;
			mouseif.rx = 0;
			mouseif.ry = 0;
		}
		mouseif.lastc += (diff / 1000) * 1000;
	}

#if defined(VAEG_EXT)
	diff = clock - rapidlastc;
	if (diff > 200000 || diff < 0) {
		mouseif.rapid ^= 0xa0;
		rapidlastc = clock;
	}
#endif
}

void mouseint(NEVENTITEM item) {

	if (item->flag & NEVENT_SETEVENT) {
		if (!(mouseif.upd8255.portc & 0x10)) {
			pic_setirq(0x0d);
			nevent_set(NEVENT_MOUSE, mouseif.intrclock << mouseif.timing,
												mouseint, NEVENT_RELATIVE);
		}
	}
}

static void setportc(REG8 value) {

	if ((value & 0x80) && (!(mouseif.upd8255.portc & 0x80))) {
		SINT16 lx;
		SINT16 ly;
		SINT16 min_step = np2cfg.slowmous ? -16 : -128;
		SINT16 max_step = np2cfg.slowmous ? +15 : +127;
		calc_mousexy();
		lx = mouseif.x;
		ly = mouseif.y;
		if (lx > max_step) lx = max_step;
		else if (lx < min_step) lx = min_step;
		if (ly > max_step) ly = max_step;
		else if (ly < min_step) ly = min_step;
		mouseif.latch_x = lx;
		mouseif.latch_y = ly;
		/* Carry over residual delta instead of truncating */
		mouseif.x -= lx;
		mouseif.y -= ly;
		mouseif_limitcounter = 0;
	}
	if ((value ^ mouseif.upd8255.portc) & 0x10) {
		if (!(value & 0x10)) {
			if (!nevent_iswork(NEVENT_MOUSE)) {
				// 割り込みを入れとく → 割り込みはやめとく ver0.86 rev51
				//pic_setirq(0x0d);
				nevent_set(NEVENT_MOUSE, mouseif.intrclock << mouseif.timing,
												mouseint, NEVENT_ABSOLUTE);
			}
		}
	}
	mouseif.upd8255.portc = (UINT8)value;
}


// ---- I/O

static void IOOUTCALL mouseif_o7fd9(UINT port, REG8 dat) {

	mouseif.upd8255.porta = dat;
	(void)port;
}

static void IOOUTCALL mouseif_o7fdb(UINT port, REG8 dat) {

	mouseif.upd8255.portb = dat;
	(void)port;
}

static void IOOUTCALL mouseif_o7fdd(UINT port, REG8 dat) {

	setportc(dat);
	(void)port;
}

static void IOOUTCALL mouseif_o7fdf(UINT port, REG8 dat) {

	REG8	portc;
	UINT	sft;

	portc = 0;
	if (dat & uPD8255_CTRL) {
		mouseif.upd8255.mode = (UINT8)dat;
#if 0
		pic_resetirq(0x0d);
		nevent_set(NEVENT_MOUSE, mouseif.intrclock << mouseif.timing,
												mouseint, NEVENT_ABSOLUTE);
#endif
	}
	else {
		sft = (dat >> 1) & 7;
		portc = mouseif.upd8255.portc;
		portc &= (~(1 << sft));
		portc |= (dat & 1) << sft;
	}
	setportc(portc);
	(void)port;
}

static REG8 IOINPCALL mouseif_i7fd9(UINT port) {

	SINT16	x;
	SINT16	y;
	REG8	ret;
	REG8	portc;

	if (mouseif.upd8255.mode & uPD8255_PORTA) {
		calc_mousexy();
		ret = mouseif.b;
		if (np2cfg.MOUSERAPID) {
			ret |= mouseif.rapid;
		}
		ret &= 0xf0;
#if 1
		ret |= 0x40;		// for shizuku
#else
		ret |= 0x50;
#endif
		portc = mouseif.upd8255.portc;
		if (portc & 0x80) {
			x = mouseif.latch_x;
			y = mouseif.latch_y;
		}
		else {
			x = mouseif.x;
			y = mouseif.y;
		}
		if (portc & 0x40) {
			x = y;
		}
		if (!(portc & 0x80)) {
			if (np2cfg.slowmous) {
				if (x < -16) x = -16;
				if (x > +15) x = +15;
			} else {
				if (x < -128) x = -128;
				if (x > +127) x = +127;
			}
		}
		if (!(portc & 0x20)) {
			ret |= x & 0x0f;
		}
		else {
			ret |= (x >> 4) & 0x0f;
		}
		return(ret);
	}
	else {
		return(mouseif.upd8255.porta);
	}
	(void)port;
}

static REG8 IOINPCALL mouseif_i7fdb(UINT port) {

	if (mouseif.upd8255.mode & uPD8255_PORTB) {
		return(0x40);
	}
	else {
		return(mouseif.upd8255.portb);
	}
	(void)port;
}

static REG8 IOINPCALL mouseif_i7fdd(UINT port) {

	REG8	mode;
	REG8	ret;

	mode = mouseif.upd8255.mode;
	ret = mouseif.upd8255.portc;
	if (mode & uPD8255_PORTCH) {
		ret &= 0x1f;
	}
	if (mode & uPD8255_PORTCL) {
		ret &= 0xf0;
		ret |= 0x08;
		ret |= (pccore.dipsw[2] >> 5) & 0x04;
		ret |= ((~pccore.dipsw[0]) >> 4) & 0x03;
	}
	(void)port;
	return(ret);
}

static void IOOUTCALL mouseif_obfdb(UINT port, REG8 dat) {

	mouseif.timing = dat & 3;
	(void)port;
}


// ---- I/F

void mouseif_reset(const NP2CFG *pConfig) {

	ZeroMemory(&mouseif, sizeof(mouseif));
	mouseif.upd8255.porta = 0x00;
	mouseif.upd8255.portb = 0x00;
	mouseif.upd8255.portc = 0xf0;									// ver0.82
	mouseif.upd8255.mode = 0x93;
	mouseif_changeclock();
	mouseif.latch_x = -1;
	mouseif.latch_y = -1;
	
	//mouseif.timing = 2;
	(void)pConfig;
}

void mouseif_bind(void) {

	iocore_attachout(0x7fd9, mouseif_o7fd9);
	iocore_attachout(0x7fdb, mouseif_o7fdb);
	iocore_attachout(0x7fdd, mouseif_o7fdd);
	iocore_attachout(0x7fdf, mouseif_o7fdf);
	iocore_attachinp(0x7fd9, mouseif_i7fd9);
	iocore_attachinp(0x7fdb, mouseif_i7fdb);
	iocore_attachinp(0x7fdd, mouseif_i7fdd);
	iocore_attachout(0xbfdb, mouseif_obfdb);
}

void mouseif_changeclock(void) {
	
	mouseif.intrclock = pccore.realclock / 120;
	mouseif.moveclock = pccore.realclock / 56400;
}

