        fast=attempt==0
        tag='Rápido' if fast else 'Estável'
        rate='75' if fast else '100'
        scale='50' if fast else '100'
        if not tap(tag,True):tap('✓  '+tag)
        tap('Jogar solo')
        waitfor('Clock active EE='+rate,55)
        time.sleep(30)
        state=logs()
        assert 'Started EE='+rate+' output=480x360 vk=false direct=true safeGL=true scale='+scale in state
        assert 'Fatal signal' not in state
        samples=re.findall(r'Sample ms=(\d+) ticks=(\d+) swaps=(\d+) omitted=(\d+) ee='+rate,state)
        assert len(samples)>=6
        ms,count,swaps,drop=map(sum,zip(*[tuple(map(int,s)) for s in samples[-6:]]))
        print('STATION_314_LOAD',tag,'ms',ms,'ticks',count,'swaps',swaps,'omitted',drop,
              'hz',round(count*1000/ms,2),'swaps/s',round(swaps*1000/ms,2),flush=True)
        assert ms>15000 and swaps>=3 and count>=3 and (fast or drop==0)
        raw=adb('shell','dumpsys','activity','activities')
        assert 'Ps2Player' in raw
        # Center of the GL layer, outside the launcher controls and counter.
        import struct
        colors=[]
        for pause in (0.05,0.25,0.43,0.19,0.52,0.30):
            time.sleep(pause)
            rgb=subprocess.check_output(['adb','exec-out','screencap'])
            w,h,fmt=struct.unpack('<III',rgb[:12])
            assert (w,h)==(1600,720) and fmt in (1,2)
            data=rgb[-w*h*4:]
            mid=(w*(h//2)+w//2)*4
            pixel=tuple(data[mid:mid+3])
            colors.append(pixel)
        print("STATION_314_LOAD_RGB",tag,colors,flush=True)
        assert len(set(colors))>=2
        assert all(abs(g-155)<=2 and abs(b-135)<=2 for r,g,b in colors)
        assert 'Fatal signal' not in logs()
        sh('input','keyevent','KEYCODE_BACK')
        waitfor('Session closed',25)
        sh('am','force-stop',base)
        time.sleep(2)
except Exception:
    print('FAILURE DETAIL',logs()[-2300:])
    raise
